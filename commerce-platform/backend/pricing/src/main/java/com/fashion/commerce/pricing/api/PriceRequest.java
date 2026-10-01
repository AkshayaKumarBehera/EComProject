package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.util.UUID;

/** One SKU price request. Product/group ids allow documented fallback. */
public record PriceRequest(UUID skuId, UUID productId, UUID priceGroupId, BigDecimal quantity) {
    public PriceRequest {
        if (skuId == null && productId == null && priceGroupId == null) {
            throw new IllegalArgumentException("skuId, productId or priceGroupId is required");
        }
        quantity = quantity == null ? BigDecimal.ONE : quantity;
        if (quantity.signum() <= 0) throw new IllegalArgumentException("quantity must be positive");
    }

    public static PriceRequest sku(UUID skuId, UUID productId, BigDecimal quantity) {
        return new PriceRequest(skuId, productId, null, quantity);
    }
}
