package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.money.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Full internal result. Storefront DTOs may expose a permission-safe subset.
 *
 * <h2>Why the derivation is carried, not just the number</h2>
 *
 * A rule-driven price is computed, not looked up, so "why does ACME pay 42?"
 * cannot be answered by opening a row any more. {@code basePrice} and
 * {@code adjustments} make the arithmetic reconstructible from the result
 * itself — which is what a disputed invoice, a margin report and a support call
 * all need, and what a bare total cannot give them.
 *
 * @param adjustments what was applied, in the order it was applied. Empty for a
 *        plain market price. A negotiated override appears here too, so a
 *        single list answers the question in every case.
 */
public record ContextualPrice(
    UUID skuId,
    Money listPrice,
    Money sellingPrice,
    Money basePrice,
    PriceSource source,
    UUID priceListId,
    UUID priceEntryId,
    String priceType,
    PromotionPolicy promotionPolicy,
    BigDecimal minimumQuantity,
    BigDecimal maximumQuantity,
    Instant validFrom,
    Instant validTo,
    Instant calculatedAt,
    boolean fxFallback,
    List<AppliedAdjustment> adjustments
) {
    public ContextualPrice {
        adjustments = adjustments == null ? List.of() : List.copyOf(adjustments);
    }

    /**
     * One step of the derivation.
     *
     * @param ruleId      the rule, or null when {@code overrideId} is set
     * @param overrideId  the negotiated exception, or null when a rule applied
     * @param tierId      the quantity tier that supplied the adjustment, if any
     * @param resultingAmount the running amount after this step, so a reader
     *        never has to re-run the arithmetic to see where a number came from
     */
    public record AppliedAdjustment(
        UUID ruleId,
        UUID overrideId,
        UUID tierId,
        String code,
        RuleScopeType scopeType,
        RuleTargetType targetType,
        PriceAdjustmentType adjustmentType,
        BigDecimal adjustmentValue,
        BigDecimal resultingAmount
    ) {}

    /** Whether anything customer-specific moved this price off its market base. */
    public boolean isCustomerSpecific() { return !adjustments.isEmpty(); }
}
