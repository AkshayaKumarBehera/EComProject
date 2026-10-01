package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * A negotiated SKU exception.
 *
 * <p>{@code partyId} is one field rather than three nullable ones, so a row
 * naming both an organization and a customer cannot be expressed here at all.
 * The table enforces the same thing; this makes it unreachable rather than
 * merely rejected.
 */
public record PriceOverrideCommand(
    RuleScopeType scopeType,
    UUID partyId,
    UUID skuId,
    String currencyCode,
    BigDecimal fixedPrice,
    BigDecimal listPrice,
    Integer minQuantity,
    Integer maxQuantity,
    String reason,
    int priority,
    Instant validFrom,
    Instant validTo
) {
    private static final Set<RuleScopeType> NEGOTIABLE =
        Set.of(RuleScopeType.CUSTOMER, RuleScopeType.ORGANIZATION, RuleScopeType.CONTRACT);

    public void validate() {
        require(scopeType != null && NEGOTIABLE.contains(scopeType),
            "An override is negotiated with a customer, organization or contract; "
          + "anything broader belongs in a rule, where it is one row instead of thousands");
        require(partyId != null, "An override must name the party it was agreed with");
        require(skuId != null, "An override names one SKU");
        require(currencyCode != null && !currencyCode.isBlank(),
            "An override is an amount and needs a currency");
        require(fixedPrice != null && fixedPrice.signum() >= 0,
            "A negotiated price cannot be negative");
        require(listPrice == null || listPrice.compareTo(fixedPrice) >= 0,
            "The list price an override is measured against cannot be below the price itself");
        require(minQuantity == null || minQuantity > 0, "A quantity band must start at 1 or more");
        require(maxQuantity == null || minQuantity == null || maxQuantity >= minQuantity,
            "A quantity band cannot end below where it starts");
        require(validFrom == null || validTo == null || validFrom.isBefore(validTo),
            "An override cannot end before it starts");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
