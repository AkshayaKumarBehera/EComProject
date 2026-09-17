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
    /** The market the shopper is buying in; null resolves store-wide prices only. */
    UUID marketId,
    String currency,
    int quantity,
    Instant at
) {
    /**
     * A query with no market — a store-scoped lookup, as every caller made
     * before markets existed.
     *
     * <p>Kept so introducing the market dimension does not require every call
     * site to be edited in the same change that adds it; callers adopt the
     * market as their own context gains one.
     */
    public PriceQuery(UUID variantId, UUID productId, UUID priceGroupId, Set<UUID> segmentIds,
                      UUID storeId, String currency, int quantity, Instant at) {
        this(variantId, productId, priceGroupId, segmentIds, storeId, null, currency, quantity, at);
    }

    public PriceQuery {
        if (currency == null) throw new IllegalArgumentException("currency is required");
        if (quantity < 1) throw new IllegalArgumentException("quantity must be >= 1");
        if (at == null) at = Instant.now();
        if (segmentIds == null) segmentIds = Set.of();
    }

    /** Same context, different market. Used when a shopper switches market. */
    public PriceQuery withMarket(UUID newMarketId) {
        return new PriceQuery(variantId, productId, priceGroupId, segmentIds,
                              storeId, newMarketId, currency, quantity, at);
    }

    /** Same context, different SKU. Used to roll a style's variants up into a range. */
    public PriceQuery withVariant(UUID newVariantId) {
        return new PriceQuery(newVariantId, productId, priceGroupId, segmentIds,
                              storeId, marketId, currency, quantity, at);
    }
}
