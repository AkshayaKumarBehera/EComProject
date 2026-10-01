package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What an operator asked for when writing a rule.
 *
 * <p>Validation lives here rather than in the controller because the same rule
 * can arrive from the Backoffice, an import or a test fixture, and a check that
 * only one of those routes performs is a check the other two get to skip.
 */
public record PriceRuleCommand(
    String code,
    String name,
    String description,
    RuleScopeType scopeType,
    UUID scopeId,
    RuleTargetType targetType,
    UUID targetId,
    PriceAdjustmentType adjustmentType,
    BigDecimal adjustmentValue,
    String currencyCode,
    UUID marketId,
    UUID websiteMarketId,
    UUID storeId,
    int priority,
    StackingPolicy stackingPolicy,
    String stackingGroup,
    PromotionPolicy promotionPolicy,
    Instant validFrom,
    Instant validTo,
    List<Tier> tiers
) {
    public PriceRuleCommand {
        tiers = tiers == null ? List.of() : List.copyOf(tiers);
    }

    public record Tier(int minQuantity, Integer maxQuantity, PriceAdjustmentType adjustmentType,
                       BigDecimal adjustmentValue, int priority,
                       Instant validFrom, Instant validTo) {}

    public void validate() {
        require(code != null && !code.isBlank(), "code is required");
        require(name != null && !name.isBlank(), "name is required");
        require(scopeType != null, "scopeType is required");
        require(targetType != null, "targetType is required");
        require(adjustmentType != null, "adjustmentType is required");
        require(adjustmentValue != null, "adjustmentValue is required");

        require(!scopeType.requiresScopeId() || scopeId != null,
            scopeType + " names a party, so scopeId is required");
        require(scopeType.requiresScopeId() || scopeId == null,
            "A GLOBAL rule applies to everyone and must not name a party");
        require(!targetType.requiresTargetId() || targetId != null,
            targetType + " names something, so targetId is required");
        require(targetType.requiresTargetId() || targetId == null,
            "An ALL_PRODUCTS rule must not name a target");

        require(adjustmentValue.signum() >= 0,
            "adjustmentValue carries no sign; the direction is the adjustment type");
        require(adjustmentType != PriceAdjustmentType.PERCENT_DISCOUNT
                || adjustmentValue.compareTo(new BigDecimal("100")) <= 0,
            "A discount cannot exceed 100%");
        require(adjustmentType != PriceAdjustmentType.PRICE_FACTOR
                || adjustmentValue.signum() > 0, "A price factor must be greater than zero");
        require(!adjustmentType.isMonetary() || (currencyCode != null && !currencyCode.isBlank()),
            adjustmentType + " is an amount and needs the currency it is denominated in");

        require(validFrom == null || validTo == null || validFrom.isBefore(validTo),
            "A rule cannot end before it starts");
        require(stackingPolicy != StackingPolicy.STACKABLE_WITHIN_GROUP
                || (stackingGroup != null && !stackingGroup.isBlank()),
            "STACKABLE_WITHIN_GROUP needs a stacking group to stack within");

        tiers.forEach(tier -> {
            require(tier.minQuantity() > 0, "A quantity band must start at 1 or more");
            require(tier.maxQuantity() == null || tier.maxQuantity() >= tier.minQuantity(),
                "A quantity band cannot end below where it starts");
            require(tier.adjustmentType() != null && tier.adjustmentValue() != null,
                "Every quantity band needs an adjustment");
            require(tier.adjustmentValue().signum() >= 0,
                "A band's adjustment carries no sign either");
            require(!tier.adjustmentType().isMonetary()
                    || (currencyCode != null && !currencyCode.isBlank()),
                "A band with a fixed amount needs the rule to name a currency");
        });
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
