package com.fashion.commerce.pricing.api;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Everything needed to resolve one price. Nulls mean "not targeted". */
public record PriceQuery(
    UUID variantId,
    UUID productId,
    UUID priceGroupId,
    Set<UUID> segmentIds,
    UUID storeId,
    String currency,
    int quantity,
    Instant at
) {
    public PriceQuery {
        if (currency == null) throw new IllegalArgumentException("currency is required");
        if (quantity < 1) throw new IllegalArgumentException("quantity must be >= 1");
        if (at == null) at = Instant.now();
        if (segmentIds == null) segmentIds = Set.of();
    }

    /** Same context, different SKU. Used to roll a style's variants up into a range. */
    public PriceQuery withVariant(UUID newVariantId) {
        return new PriceQuery(newVariantId, productId, priceGroupId, segmentIds,
                              storeId, currency, quantity, at);
    }
}
