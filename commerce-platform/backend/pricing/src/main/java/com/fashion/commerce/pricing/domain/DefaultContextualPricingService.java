package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.catalog.api.ProductPricingTargets;
import com.fashion.commerce.catalog.api.ProductTargetingDirectory;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.api.ContextualPrice.AppliedAdjustment;
import com.fashion.commerce.pricing.persistence.PriceOverrideRepository;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.pricing.persistence.PriceRuleRepository;
import com.fashion.commerce.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Derives a customer's price instead of looking it up.
 *
 * <pre>
 *   shared market Price Entry
 * + reusable Price Rules (+ quantity tiers)
 * + sparse negotiated Price Overrides
 * -> ResolvedPrice
 * </pre>
 *
 * <p>The model this replaced stored a customer's price as a row per SKU, which
 * made a million customers against a hundred thousand SKUs a table nobody could
 * write, let alone keep true as the catalogue moved. The facts are far smaller
 * than their expansion: "ACME gets 25% off shirts" is one row, and it is still
 * one row after the thousandth shirt is launched.
 *
 * <p>Single and bulk resolution share one engine. That is not tidiness — it is
 * the only way the price a shopper sees on a listing page and the price they
 * are charged in the cart cannot disagree, because there is no second
 * implementation to drift.
 */
@Service
class DefaultContextualPricingService implements PricingService, BulkPricingService {

    /** No generated UUID equals this, and an empty IN list will not compile to SQL. */
    private static final UUID NO_MATCH = new UUID(0L, 0L);

    private final PriceRowRepository rows;
    private final PriceRuleRepository rules;
    private final PriceOverrideRepository overrides;
    private final ProductTargetingDirectory targeting;
    private final PriceRoundingService rounding;

    DefaultContextualPricingService(PriceRowRepository rows, PriceRuleRepository rules,
                                    PriceOverrideRepository overrides,
                                    ProductTargetingDirectory targeting,
                                    PriceRoundingService rounding) {
        this.rows = rows;
        this.rules = rules;
        this.overrides = overrides;
        this.targeting = targeting;
        this.rounding = rounding;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ContextualPrice> resolvePrice(PricingContext context, PriceRequest request) {
        int quantity = integerQuantity(request.quantity());
        List<PriceRow> candidates = rows.findCandidates(request.skuId(), request.productId(),
            request.priceGroupId(), context.storeId(), context.marketId(),
            context.currencyCode(), quantity);
        return Optional.ofNullable(
            resolve(context, request, quantity, candidates, loadTargets(context, List.of(request)),
                loadRules(context), loadOverrides(context, List.of(request))));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ContextualPrice> resolvePrices(PricingContext context,
                                                    Collection<PriceRequest> requests) {
        if (requests == null || requests.isEmpty()) return Map.of();
        if (requests.stream().anyMatch(request -> request.skuId() == null)) {
            throw new IllegalArgumentException("Bulk pricing requires a skuId for every request");
        }

        Map<UUID, PriceRequest> bySku = requests.stream()
            .collect(Collectors.toMap(PriceRequest::skuId, Function.identity(),
                (left, right) -> right, LinkedHashMap::new));
        int maximumQuantity = bySku.values().stream()
            .mapToInt(request -> integerQuantity(request.quantity())).max().orElse(1);
        Set<UUID> productIds = idsOf(bySku.values(), PriceRequest::productId);
        Set<UUID> priceGroupIds = idsOf(bySku.values(), PriceRequest::priceGroupId);

        List<PriceRow> candidates = rows.findBulkCandidates(bySku.keySet(), productIds,
            priceGroupIds, context.storeId(), context.marketId(), context.currencyCode(),
            maximumQuantity);

        // Three queries for a whole page, not three per tile. Targeting, rules
        // and overrides are all read once here and shared across every request.
        Map<UUID, ProductPricingTargets> targets = loadTargets(context, bySku.values());
        List<PriceRule> applicable = loadRules(context);
        List<PriceOverride> negotiated = loadOverrides(context, bySku.values());

        Map<UUID, ContextualPrice> resolved = new LinkedHashMap<>();
        bySku.forEach((skuId, request) -> {
            ContextualPrice price = resolve(context, request, integerQuantity(request.quantity()),
                candidates, targets, applicable, negotiated);
            if (price != null) resolved.put(skuId, price);
        });
        return Map.copyOf(resolved);
    }

    // ------------------------------------------------------------ the pipeline

    private ContextualPrice resolve(PricingContext context, PriceRequest request, int quantity,
                                    List<PriceRow> candidates,
                                    Map<UUID, ProductPricingTargets> targets,
                                    List<PriceRule> applicable,
                                    List<PriceOverride> negotiated) {
        PriceRow base = candidates.stream()
            .filter(row -> applies(row, context, request, quantity))
            .max(order(context))
            .orElse(null);

        // A negotiated price outranks every rule and needs no base to stand on:
        // two parties agreed on a number, and no percentage should be able to
        // beat it or be required to derive it.
        PriceOverride override = negotiated.stream()
            .filter(candidate -> candidate.applies(context, request.skuId(), quantity))
            .max(Comparator.comparingInt(PriceOverride::specificity)
                .thenComparingInt(PriceOverride::getPriority)
                .thenComparing(Comparator.comparing(PriceOverride::getFixedPrice).reversed())
                .thenComparing(PriceOverride::getId))
            .orElse(null);
        if (override != null) return fromOverride(context, request, base, override);

        if (base == null) return null;

        ProductPricingTargets productTargets = request.productId() == null
            ? null : targets.get(request.productId());
        List<PriceRule> matching = applicable.stream()
            .filter(rule -> rule.applies(context, productTargets, request.skuId()))
            .sorted(ranking())
            .toList();

        return matching.isEmpty()
            ? fromBase(context, request, base)
            : fromRules(context, request, base, matching, quantity);
    }

    /**
     * Ranking. Highest specificity first, then priority, then code.
     *
     * <p>Code is the final tie-break and it is there on purpose: without a total
     * order, two equally specific rules would be separated by whatever order the
     * database returned them in, and a customer's price would change when an
     * unrelated row was inserted. Deterministic-but-arbitrary beats
     * nondeterministic every time.
     */
    private static Comparator<PriceRule> ranking() {
        return Comparator.comparingInt(PriceRule::specificity).reversed()
            .thenComparing(Comparator.comparingInt(PriceRule::getPriority).reversed())
            .thenComparing(PriceRule::getCode);
    }

    private ContextualPrice fromBase(PricingContext context, PriceRequest request, PriceRow base) {
        // Deliberately not rounded. This amount was published by a merchant, not
        // computed; running a rounding rule over it would quietly restate a
        // price somebody chose to the paisa.
        Currency currency = Currency.getInstance(base.getCurrency());
        Money selling = new Money(base.getAmount(), currency);
        Money list = new Money(base.getMrp() == null ? base.getAmount() : base.getMrp(), currency);
        return assemble(request, base, list, selling, selling,
            base.getPriceList().getPromotionPolicy(), context.at(), List.of());
    }

    private ContextualPrice fromRules(PricingContext context, PriceRequest request, PriceRow base,
                                      List<PriceRule> matching, int quantity) {
        PriceRule winner = matching.get(0);
        List<PriceRule> chain = chainFor(winner, matching);

        BigDecimal amount = base.getAmount();
        List<AppliedAdjustment> applied = new ArrayList<>();

        if (winner.getStackingPolicy() == StackingPolicy.BEST_PRICE) {
            // Every eligible rule is evaluated against the base independently and
            // the cheapest result wins. Specificity decided only who was eligible.
            PriceRule best = null;
            BigDecimal bestAmount = null;
            for (PriceRule rule : matching) {
                PriceRule.Adjustment adjustment = rule.adjustmentFor(quantity, context.at());
                BigDecimal candidate = adjustment.type().applyTo(base.getAmount(), adjustment.value());
                if (bestAmount == null || candidate.compareTo(bestAmount) < 0) {
                    bestAmount = candidate;
                    best = rule;
                }
            }
            amount = bestAmount;
            applied.add(record(best, best.adjustmentFor(quantity, context.at()), amount));
        } else {
            for (PriceRule rule : chain) {
                PriceRule.Adjustment adjustment = rule.adjustmentFor(quantity, context.at());
                amount = adjustment.type().applyTo(amount, adjustment.value());
                applied.add(record(rule, adjustment, amount));
            }
        }

        BigDecimal rounded = rounding
            .round(amount, base.getCurrency(), context.marketId()).commerciallyRounded();
        if (!applied.isEmpty() && rounded.compareTo(amount) != 0) {
            AppliedAdjustment last = applied.get(applied.size() - 1);
            applied.set(applied.size() - 1, new AppliedAdjustment(last.ruleId(), last.overrideId(),
                last.tierId(), last.code(), last.scopeType(), last.targetType(),
                last.adjustmentType(), last.adjustmentValue(), rounded));
        }

        Currency currency = Currency.getInstance(base.getCurrency());
        Money list = new Money(base.getMrp() == null ? base.getAmount() : base.getMrp(), currency);
        return assemble(request, base, list, new Money(rounded, currency),
            new Money(base.getAmount(), currency),
            mostRestrictive(base.getPriceList().getPromotionPolicy(), applied(chain, winner)),
            context.at(), applied);
    }

    /**
     * The rules that actually get applied, given the winner's stacking policy.
     *
     * <p>EXCLUSIVE is the default and it is a commercial decision: a retail
     * price of 100 with a generic B2B rule at -10%, a GOLD rule at -20% and a
     * contract rule at -25% must not silently become 54. Each of those was
     * negotiated as the price, not as a layer.
     */
    private static List<PriceRule> chainFor(PriceRule winner, List<PriceRule> matching) {
        return switch (winner.getStackingPolicy()) {
            case EXCLUSIVE, FIRST_MATCH, BEST_PRICE -> List.of(winner);
            case STACKABLE -> matching.stream()
                .filter(rule -> rule == winner || rule.getStackingPolicy() == StackingPolicy.STACKABLE)
                .toList();
            case STACKABLE_WITHIN_GROUP -> matching.stream()
                .filter(rule -> rule == winner
                    || (rule.getStackingPolicy() == StackingPolicy.STACKABLE_WITHIN_GROUP
                        && Objects.equals(rule.getStackingGroup(), winner.getStackingGroup())))
                .toList();
        };
    }

    private static List<PriceRule> applied(List<PriceRule> chain, PriceRule winner) {
        return chain.isEmpty() ? List.of(winner) : chain;
    }

    private ContextualPrice fromOverride(PricingContext context, PriceRequest request,
                                         PriceRow base, PriceOverride override) {
        Currency currency = Currency.getInstance(override.getCurrencyCode());
        BigDecimal listAmount = override.getListPrice() != null ? override.getListPrice()
            : base != null && base.getMrp() != null ? base.getMrp()
            : base != null ? base.getAmount()
            : override.getFixedPrice();
        AppliedAdjustment adjustment = new AppliedAdjustment(null, override.getId(), null,
            override.getReason(), override.getScopeType(), RuleTargetType.SKU,
            PriceAdjustmentType.FIXED_PRICE, override.getFixedPrice(), override.getFixedPrice());
        return assemble(request, base, new Money(listAmount, currency),
            new Money(override.getFixedPrice(), currency),
            new Money(base == null ? override.getFixedPrice() : base.getAmount(), currency),
            // A negotiated price is the whole deal. Letting a cart voucher stack
            // on top of one is how a contract gets discounted twice.
            PromotionPolicy.NO_PROMOTIONS, context.at(), List.of(adjustment));
    }

    private ContextualPrice assemble(PriceRequest request, PriceRow base, Money list, Money selling,
                                     Money basePrice, PromotionPolicy policy, Instant at,
                                     List<AppliedAdjustment> adjustments) {
        return new ContextualPrice(request.skuId(), list, selling, basePrice,
            base == null ? PriceSource.CONTRACT : base.getPriceSource(),
            base == null ? null : base.getPriceList().getId(),
            base == null ? null : base.getId(),
            base == null ? "CONTRACT" : base.getPriceList().getPriceType(),
            policy,
            BigDecimal.valueOf(base == null ? 1 : base.getMinQty()),
            base == null || base.getMaxQty() == null ? null : BigDecimal.valueOf(base.getMaxQty()),
            base == null ? null : base.getValidFrom(), base == null ? null : base.getValidTo(),
            at, false, adjustments);
    }

    private static AppliedAdjustment record(PriceRule rule, PriceRule.Adjustment adjustment,
                                            BigDecimal resulting) {
        return new AppliedAdjustment(rule.getId(), null, adjustment.tierId(), rule.getCode(),
            rule.getScopeType(), rule.getTargetType(), adjustment.type(), adjustment.value(),
            resulting);
    }

    /** The strictest policy any contributor asked for. Restrictions never dilute. */
    private static PromotionPolicy mostRestrictive(PromotionPolicy listPolicy,
                                                   List<PriceRule> applied) {
        PromotionPolicy strictest = listPolicy == null ? PromotionPolicy.ALLOW_PROMOTIONS : listPolicy;
        for (PriceRule rule : applied) {
            if (rank(rule.getPromotionPolicy()) > rank(strictest)) strictest = rule.getPromotionPolicy();
        }
        return strictest;
    }

    private static int rank(PromotionPolicy policy) {
        return switch (policy) {
            case ALLOW_PROMOTIONS -> 0;
            case SELECTED_PROMOTIONS_ONLY -> 1;
            case NO_PROMOTIONS -> 2;
        };
    }

    // ------------------------------------------------------------------ loading

    private Map<UUID, ProductPricingTargets> loadTargets(PricingContext context,
                                                         Collection<PriceRequest> requests) {
        // Only needed to evaluate category/brand/collection/group rules. A
        // context that can match no such rule skips the query entirely, which is
        // every anonymous B2C request on a deployment with no rules configured.
        Set<UUID> productIds = idsOf(requests, PriceRequest::productId);
        return productIds.contains(NO_MATCH) ? Map.of() : targeting.targetsFor(productIds);
    }

    private List<PriceRule> loadRules(PricingContext context) {
        return rules.findApplicable(orNoMatch(context.customerId()),
            orNoMatch(context.organizationId()), orNoMatch(context.contractId()),
            orNoMatch(context.customerGroupIds()), orNoMatch(context.organizationGroupIds()),
            orNoMatch(context.marketId()), orNoMatch(context.storeId()), context.currencyCode());
    }

    private List<PriceOverride> loadOverrides(PricingContext context,
                                              Collection<PriceRequest> requests) {
        // An override always names a party. A shopper who is nobody in
        // particular cannot have negotiated one, so the query is skipped rather
        // than run with three nulls that can match nothing.
        if (context.customerId() == null && context.organizationId() == null
                && context.contractId() == null) {
            return List.of();
        }
        Set<UUID> skuIds = idsOf(requests, PriceRequest::skuId);
        if (skuIds.contains(NO_MATCH)) return List.of();
        return overrides.findApplicable(skuIds, orNoMatch(context.customerId()),
            orNoMatch(context.organizationId()), orNoMatch(context.contractId()),
            context.currencyCode());
    }

    private static Set<UUID> idsOf(Collection<PriceRequest> requests,
                                   Function<PriceRequest, UUID> extractor) {
        Set<UUID> ids = requests.stream().map(extractor).filter(Objects::nonNull)
            .collect(Collectors.toCollection(LinkedHashSet::new));
        return ids.isEmpty() ? Set.of(NO_MATCH) : ids;
    }

    private static UUID orNoMatch(UUID id) { return id == null ? NO_MATCH : id; }

    private static Collection<UUID> orNoMatch(Set<UUID> ids) {
        return ids == null || ids.isEmpty() ? Set.of(NO_MATCH) : ids;
    }

    // -------------------------------------------------------- base price ranking

    private boolean applies(PriceRow row, PricingContext context, PriceRequest request,
                            int quantity) {
        boolean target = row.getVariantId() != null && row.getVariantId().equals(request.skuId())
            || row.getProductId() != null && row.getProductId().equals(request.productId())
            || row.getPriceGroupId() != null && row.getPriceGroupId().equals(request.priceGroupId());
        return target
            && row.isValidAt(context.at())
            && row.containsQuantity(quantity)
            && (row.getSegmentId() == null || context.customerGroupIds().contains(row.getSegmentId()))
            && row.getPriceList().applies(context);
    }

    private Comparator<PriceRow> order(PricingContext context) {
        return Comparator
            .comparingInt((PriceRow row) -> row.getPriceList().scopeSpecificity(context))
            .thenComparingInt(row -> row.getPriceList().getPriority())
            .thenComparingInt(this::targetSpecificity)
            .thenComparingInt(PriceRow::specificity)
            .thenComparingInt(PriceRow::getMinQty)
            // A band that names both ends is the narrower statement, so it wins
            // over an open-ended one covering the same quantity; among bounded
            // bands the tighter ceiling wins. Mapping an absent ceiling to
            // MIN_VALUE is what puts it last rather than first.
            .thenComparingInt(row -> row.getMaxQty() == null ? Integer.MIN_VALUE : -row.getMaxQty())
            .thenComparing(Comparator.comparing(PriceRow::getAmount).reversed())
            .thenComparing(row -> row.getId() == null ? NO_MATCH : row.getId());
    }

    private int targetSpecificity(PriceRow row) {
        if (row.getVariantId() != null) return 3;
        if (row.getProductId() != null) return 2;
        return 1;
    }

    private static int integerQuantity(BigDecimal quantity) {
        try {
            return quantity.intValueExact();
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException("Apparel SKU quantity must be a whole number", error);
        }
    }
}
