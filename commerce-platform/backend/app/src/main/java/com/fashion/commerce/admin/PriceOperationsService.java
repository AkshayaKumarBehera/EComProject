package com.fashion.commerce.admin;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.api.PriceListAdminService.PriceListView;
import com.fashion.commerce.pricing.api.PriceOverrideAdminService.OverrideView;
import com.fashion.commerce.pricing.api.PriceRuleAdminService.RuleView;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The contextual pricing writes, audited in the same transaction.
 *
 * <h2>What this does and does not cover</h2>
 *
 * The original price-row surface — pricing a variant or a style, repricing,
 * withdrawing, bulk import — has been audited by {@link MerchandisingService}
 * since it was written, and stays there. Everything added from V56 onward went
 * straight to its domain service with no trail at all: price lists, contextual
 * entries, FX rates and generation, rounding rules, and the rules and overrides
 * that now carry every customer-specific price on the platform.
 *
 * <p>Those are covered here, and deliberately not duplicated from
 * MerchandisingService. Two façades auditing one act would put two rows in the
 * trail for it, and a reader counting price changes would double them.
 *
 * <h2>Before and after</h2>
 *
 * A status change or an edit records the previous value, because the question
 * asked weeks later is not "was this edited" but "what was it before".
 * {@code staff_audit.detail} is JSONB and holds that comfortably — which is why
 * V61 drops the separate {@code price_audit} table that V56 created and nothing
 * ever wrote to, rather than starting to write to it now. Two trails would mean
 * two answers.
 */
@Service
public class PriceOperationsService {

    private final PriceMaintenanceService prices;
    private final PriceListAdminService priceLists;
    private final PriceRuleAdminService rules;
    private final PriceOverrideAdminService overrides;
    private final FxRateAdminService fxRates;
    private final FxPriceGenerationService fxGeneration;
    private final PriceRoundingAdminService roundingRules;
    private final StaffAudit audit;

    PriceOperationsService(PriceMaintenanceService prices, PriceListAdminService priceLists,
                           PriceRuleAdminService rules, PriceOverrideAdminService overrides,
                           FxRateAdminService fxRates, FxPriceGenerationService fxGeneration,
                           PriceRoundingAdminService roundingRules, StaffAudit audit) {
        this.prices = prices;
        this.priceLists = priceLists;
        this.rules = rules;
        this.overrides = overrides;
        this.fxRates = fxRates;
        this.fxGeneration = fxGeneration;
        this.roundingRules = roundingRules;
        this.audit = audit;
    }

    private static String actor() { return CurrentStaff.require().email(); }

    // --------------------------------------------------------- price entries

    @Transactional
    public UUID createEntry(PriceMaintenanceService.PriceEntryCommand command) {
        UUID id = prices.createEntry(command, actor());
        audit.record("PRICE_ENTRY_CREATED", "PRICE_ROW", id.toString(),
            detail("priceListId", command.priceListId(), "variantId", command.variantId(),
                "productId", command.productId(), "sellingPrice", command.sellingPrice(),
                "listPrice", command.listPrice(), "minQuantity", command.minQuantity(),
                "maxQuantity", command.maxQuantity(), "source", command.source()));
        return id;
    }

    // ----------------------------------------------------------- price lists

    @Transactional
    public UUID createPriceList(PriceListCommand command) {
        UUID id = priceLists.create(command, actor());
        audit.record("PRICE_LIST_CREATED", "PRICE_LIST", id.toString(),
            detail("code", command.code(), "currency", command.currency(),
                "priceType", command.priceType(), "marketId", command.marketId(),
                "websiteMarketId", command.websiteMarketId(), "storeId", command.storeId()));
        return id;
    }

    @Transactional
    public PriceListView updatePriceList(UUID id, long version, PriceListCommand command) {
        PriceListView updated = priceLists.update(id, version, command, actor());
        audit.record("PRICE_LIST_EDITED", "PRICE_LIST", id.toString(),
            detail("code", updated.code(), "currency", updated.currency(),
                "priceType", updated.priceType(), "priority", updated.priority()));
        return updated;
    }

    @Transactional
    public PriceListView changePriceListStatus(UUID id, long version, String status) {
        PriceListView before = priceLists.get(id);
        PriceListView updated = priceLists.changeStatus(id, version, status, actor());
        audit.record("PRICE_LIST_STATUS_CHANGED", "PRICE_LIST", id.toString(),
            detail("code", updated.code(), "previousStatus", before.status(),
                "status", updated.status()));
        return updated;
    }

    // ----------------------------------------------------------------- rules

    @Transactional
    public UUID createRule(PriceRuleCommand command) {
        UUID id = rules.create(command, actor());
        audit.record("PRICE_RULE_CREATED", "PRICE_RULE", id.toString(), ruleDetail(command));
        return id;
    }

    @Transactional
    public RuleView updateRule(UUID id, long version, PriceRuleCommand command) {
        RuleView before = rules.get(id);
        RuleView updated = rules.update(id, version, command, actor());
        Map<String, Object> detail = ruleDetail(command);
        detail.put("previousAdjustmentType", before.adjustmentType());
        detail.put("previousAdjustmentValue", before.adjustmentValue());
        audit.record("PRICE_RULE_EDITED", "PRICE_RULE", id.toString(), detail);
        return updated;
    }

    @Transactional
    public RuleView changeRuleStatus(UUID id, long version, String status) {
        RuleView before = rules.get(id);
        RuleView updated = rules.changeStatus(id, version, status, actor());
        // Activation is the moment a rule starts moving money, so it is the
        // entry most likely to be read back. Scope and target are repeated into
        // the detail rather than left to a join against a row that may since
        // have been edited again.
        audit.record("PRICE_RULE_STATUS_CHANGED", "PRICE_RULE", id.toString(),
            detail("code", updated.code(), "previousStatus", before.status(),
                "status", updated.status(), "scopeType", updated.scopeType(),
                "scopeId", updated.scopeId(), "targetType", updated.targetType(),
                "targetId", updated.targetId(), "adjustmentType", updated.adjustmentType(),
                "adjustmentValue", updated.adjustmentValue()));
        return updated;
    }

    private static Map<String, Object> ruleDetail(PriceRuleCommand command) {
        return detail("code", command.code(), "scopeType", command.scopeType(),
            "scopeId", command.scopeId(), "targetType", command.targetType(),
            "targetId", command.targetId(), "adjustmentType", command.adjustmentType(),
            "adjustmentValue", command.adjustmentValue(), "currencyCode", command.currencyCode(),
            "stackingPolicy", command.stackingPolicy(), "tiers", command.tiers().size());
    }

    // ------------------------------------------------------------- overrides

    @Transactional
    public UUID createOverride(PriceOverrideCommand command) {
        UUID id = overrides.create(command, actor());
        audit.record("PRICE_OVERRIDE_CREATED", "PRICE_OVERRIDE", id.toString(),
            detail("scopeType", command.scopeType(), "partyId", command.partyId(),
                "skuId", command.skuId(), "fixedPrice", command.fixedPrice(),
                "currencyCode", command.currencyCode(), "reason", command.reason()));
        return id;
    }

    @Transactional
    public OverrideView updateOverride(UUID id, long version, PriceOverrideCommand command) {
        OverrideView before = overrides.get(id);
        OverrideView updated = overrides.update(id, version, command, actor());
        audit.record("PRICE_OVERRIDE_EDITED", "PRICE_OVERRIDE", id.toString(),
            detail("skuId", updated.skuId(), "previousFixedPrice", before.fixedPrice(),
                "fixedPrice", updated.fixedPrice(), "currencyCode", updated.currencyCode(),
                "reason", updated.reason()));
        return updated;
    }

    @Transactional
    public OverrideView changeOverrideStatus(UUID id, long version, String status) {
        OverrideView before = overrides.get(id);
        OverrideView updated = overrides.changeStatus(id, version, status, actor());
        audit.record("PRICE_OVERRIDE_STATUS_CHANGED", "PRICE_OVERRIDE", id.toString(),
            detail("skuId", updated.skuId(), "previousStatus", before.status(),
                "status", updated.status(), "fixedPrice", updated.fixedPrice()));
        return updated;
    }

    // ------------------------------------------------------- fx and rounding

    @Transactional
    public FxRateAdminService.FxRateView createFxRate(FxRateAdminService.FxRateCommand command) {
        FxRateAdminService.FxRateView created = fxRates.create(command);
        audit.record("FX_RATE_CREATED", "FX_RATE", created.id().toString(),
            detail("baseCurrency", created.baseCurrency(), "targetCurrency",
                created.targetCurrency(), "rate", created.rate(), "provider", created.provider()));
        return created;
    }

    @Transactional
    public FxRateAdminService.FxRateView changeFxRateStatus(UUID id, long version, String status) {
        FxRateAdminService.FxRateView updated = fxRates.changeStatus(id, version, status);
        audit.record("FX_RATE_STATUS_CHANGED", "FX_RATE", id.toString(),
            detail("baseCurrency", updated.baseCurrency(), "targetCurrency",
                updated.targetCurrency(), "status", updated.status(), "rate", updated.rate()));
        return updated;
    }

    /**
     * Generating a price from an FX rate publishes a real, sellable amount, so
     * it is audited as a price creation and not merely as a conversion.
     */
    @Transactional
    public UUID generateFxPrice(UUID sourcePriceEntryId, UUID targetPriceListId, Instant at,
                                boolean replaceExistingFxDerived) {
        UUID id = fxGeneration.generate(sourcePriceEntryId, targetPriceListId, at,
            replaceExistingFxDerived);
        audit.record("FX_PRICE_GENERATED", "PRICE_ROW", id.toString(),
            detail("sourcePriceEntryId", sourcePriceEntryId, "targetPriceListId", targetPriceListId,
                "replacedExisting", replaceExistingFxDerived));
        return id;
    }

    @Transactional
    public PriceRoundingAdminService.RuleView createRoundingRule(
            PriceRoundingAdminService.RuleCommand command) {
        PriceRoundingAdminService.RuleView created = roundingRules.create(command);
        audit.record("PRICE_ROUNDING_RULE_CREATED", "PRICE_ROUNDING_RULE", created.id().toString(),
            detail("code", created.code(), "strategy", created.strategy(),
                "currency", created.currency(), "marketId", created.marketId(),
                "decimalPlaces", created.decimalPlaces()));
        return created;
    }

    @Transactional
    public PriceRoundingAdminService.RuleView changeRoundingRuleStatus(
            UUID id, long version, String status) {
        PriceRoundingAdminService.RuleView updated = roundingRules.changeStatus(id, version, status);
        audit.record("PRICE_ROUNDING_RULE_STATUS_CHANGED", "PRICE_ROUNDING_RULE", id.toString(),
            detail("code", updated.code(), "status", updated.status(),
                "strategy", updated.strategy()));
        return updated;
    }

    /**
     * Builds the detail map, skipping nulls.
     *
     * <p>{@code Map.of} rejects a null value outright and every one of these
     * carries optional fields. A LinkedHashMap also keeps the keys in the order
     * written, which is the order someone reading the trail expects them.
     */
    private static Map<String, Object> detail(Object... pairs) {
        Map<String, Object> detail = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i + 1] != null) detail.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return detail;
    }
}
