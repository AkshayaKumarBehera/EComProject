package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.catalog.api.ProductPricingTargets;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * A reusable contextual price adjustment.
 *
 * <p>The unit of commercial agreement, and deliberately not the unit of price.
 * "ACME gets 25% off shirts" is one row whether the category holds twelve SKUs
 * or twelve thousand, and stays one row when the twelve thousandth is added
 * tomorrow. The previous model stored that agreement as one price per SKU,
 * which meant the catalogue and the agreement had to be re-reconciled on every
 * product launch — and silently disagreed in between.
 */
@Entity
@Table(name = "price_rule")
public class PriceRule extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 100) private String code;
    @Column(name = "name", nullable = false, length = 180) private String name;
    @Column(name = "description", length = 500) private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 30)
    private RuleScopeType scopeType;
    @Column(name = "scope_id") private UUID scopeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 30)
    private RuleTargetType targetType;
    @Column(name = "target_id") private UUID targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_type", nullable = false, length = 30)
    private PriceAdjustmentType adjustmentType;
    @Column(name = "adjustment_value", nullable = false, precision = 19, scale = 6)
    private BigDecimal adjustmentValue;

    @Column(name = "currency_code", length = 3) private String currencyCode;
    @Column(name = "market_id") private UUID marketId;
    @Column(name = "website_market_id") private UUID websiteMarketId;
    @Column(name = "store_id") private UUID storeId;

    @Column(name = "priority", nullable = false) private int priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "stacking_policy", nullable = false, length = 30)
    private StackingPolicy stackingPolicy = StackingPolicy.EXCLUSIVE;
    @Column(name = "stacking_group", length = 60) private String stackingGroup;

    @Enumerated(EnumType.STRING)
    @Column(name = "promotion_policy", nullable = false, length = 40)
    private PromotionPolicy promotionPolicy = PromotionPolicy.ALLOW_PROMOTIONS;

    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_to") private Instant validTo;
    @Column(name = "status", nullable = false, length = 20) private String status = "DRAFT";
    @Column(name = "created_by", length = 120) private String createdBy;
    @Column(name = "updated_by", length = 120) private String updatedBy;

    // Eager because resolution needs every tier of every candidate rule and the
    // candidate set is already bounded by the scope query. Lazy here would turn
    // one ranked comparison into one query per rule.
    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true,
               fetch = FetchType.EAGER)
    private List<PriceRuleTier> tiers = new ArrayList<>();

    protected PriceRule() {}

    public static PriceRule create(PriceRuleCommand command, String actor) {
        PriceRule rule = new PriceRule();
        rule.apply(command, actor);
        rule.status = "DRAFT";
        rule.createdBy = actor;
        return rule;
    }

    public void revise(PriceRuleCommand command, String actor) {
        if ("ARCHIVED".equals(status)) {
            throw new IllegalStateException("An archived rule cannot be revised");
        }
        apply(command, actor);
    }

    public void changeStatus(String requested, String actor) {
        String next = requested == null ? "" : requested.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT", "ACTIVE", "INACTIVE", "EXPIRED", "ARCHIVED").contains(next)) {
            throw new IllegalArgumentException("Unsupported rule status: " + requested);
        }
        if ("ARCHIVED".equals(status) && !"ARCHIVED".equals(next)) {
            throw new IllegalStateException("An archived rule cannot be reactivated");
        }
        status = next;
        updatedBy = actor;
    }

    private void apply(PriceRuleCommand command, String actor) {
        command.validate();
        code = command.code().trim().toUpperCase(Locale.ROOT);
        name = command.name().trim();
        description = command.description();
        scopeType = command.scopeType();
        scopeId = command.scopeId();
        targetType = command.targetType();
        targetId = command.targetId();
        adjustmentType = command.adjustmentType();
        adjustmentValue = command.adjustmentValue();
        currencyCode = command.currencyCode() == null
            ? null : command.currencyCode().trim().toUpperCase(Locale.ROOT);
        marketId = command.marketId();
        websiteMarketId = command.websiteMarketId();
        storeId = command.storeId();
        priority = command.priority();
        stackingPolicy = command.stackingPolicy() == null
            ? StackingPolicy.EXCLUSIVE : command.stackingPolicy();
        stackingGroup = command.stackingGroup();
        promotionPolicy = command.promotionPolicy() == null
            ? PromotionPolicy.ALLOW_PROMOTIONS : command.promotionPolicy();
        validFrom = command.validFrom();
        validTo = command.validTo();
        updatedBy = actor;

        tiers.clear();
        command.tiers().forEach(tier -> tiers.add(PriceRuleTier.of(this, tier)));
        PriceRuleTier.rejectOverlaps(tiers);
    }

    public boolean isValidAt(Instant at) {
        return "ACTIVE".equals(status)
            && (validFrom == null || !at.isBefore(validFrom))
            && (validTo == null || at.isBefore(validTo));
    }

    /**
     * Whether this rule reaches this request at all.
     *
     * <p>Scope is checked through {@link PricingContext#matchesScope}, which is
     * the one place that decides whether a customer is who a deal names. The
     * commerce filters below are a separate question — where the deal is
     * honoured — and a null in any of them means "anywhere", not "nowhere".
     */
    public boolean applies(PricingContext context, ProductPricingTargets targets, UUID skuId) {
        return isValidAt(context.at())
            && context.matchesScope(scopeType, scopeId)
            && (currencyCode == null || currencyCode.equalsIgnoreCase(context.currencyCode()))
            && (marketId == null || marketId.equals(context.marketId()))
            && (websiteMarketId == null || websiteMarketId.equals(context.websiteMarketId()))
            && (storeId == null || storeId.equals(context.storeId()))
            && hitsTarget(targets, skuId);
    }

    private boolean hitsTarget(ProductPricingTargets targets, UUID skuId) {
        return switch (targetType) {
            case ALL_PRODUCTS -> true;
            case SKU -> targetId.equals(skuId);
            case PRODUCT -> targets != null && targetId.equals(targets.productId());
            case CATEGORY, BRAND, COLLECTION, PRODUCT_GROUP ->
                targets != null && targets.matches(targetId);
        };
    }

    /**
     * The adjustment for this quantity: a matching tier if there is one, the
     * rule's own otherwise.
     *
     * <p>Tiers are non-overlapping — the database enforces it with an exclusion
     * constraint — so at most one can match and the choice needs no tie-break.
     */
    public Adjustment adjustmentFor(int quantity, Instant at) {
        return tiers.stream()
            .filter(tier -> tier.covers(quantity, at))
            .findFirst()
            .map(tier -> new Adjustment(tier.getId(), tier.getAdjustmentType(),
                tier.getAdjustmentValue()))
            .orElseGet(() -> new Adjustment(null, adjustmentType, adjustmentValue));
    }

    /** @param tierId null when the rule's own adjustment applied. */
    public record Adjustment(UUID tierId, PriceAdjustmentType type, BigDecimal value) {}

    /**
     * Ranking key. Higher wins.
     *
     * <p>Scope dominates target, and both dominate priority. That ordering is
     * the commercial claim this engine makes: a deal that names you beats a deal
     * that names a category you happen to be shopping in, whatever numbers an
     * operator typed into the priority fields. Priority breaks ties inside a
     * scope-and-target pair, which is the only place it can do so safely.
     */
    public int specificity() {
        return scopeType.specificity() + targetType.specificity();
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public RuleScopeType getScopeType() { return scopeType; }
    public UUID getScopeId() { return scopeId; }
    public RuleTargetType getTargetType() { return targetType; }
    public UUID getTargetId() { return targetId; }
    public PriceAdjustmentType getAdjustmentType() { return adjustmentType; }
    public BigDecimal getAdjustmentValue() { return adjustmentValue; }
    public String getCurrencyCode() { return currencyCode; }
    public UUID getMarketId() { return marketId; }
    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getStoreId() { return storeId; }
    public int getPriority() { return priority; }
    public StackingPolicy getStackingPolicy() { return stackingPolicy; }
    public String getStackingGroup() { return stackingGroup; }
    public PromotionPolicy getPromotionPolicy() { return promotionPolicy; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
    public String getStatus() { return status; }
    public List<PriceRuleTier> getTiers() { return List.copyOf(tiers); }
}
