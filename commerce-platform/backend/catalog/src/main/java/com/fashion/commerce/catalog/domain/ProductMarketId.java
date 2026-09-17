package com.fashion.commerce.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class ProductMarketId implements Serializable {

    @Column(name = "product_id", nullable = false) private UUID productId;
    /** A bare id: catalog must not depend on the store module, which owns Market. */
    @Column(name = "market_id", nullable = false) private UUID marketId;

    protected ProductMarketId() {}

    public ProductMarketId(UUID productId, UUID marketId) {
        this.productId = productId;
        this.marketId = marketId;
    }

    public UUID getProductId() { return productId; }
    public UUID getMarketId() { return marketId; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof ProductMarketId that
            && Objects.equals(productId, that.productId)
            && Objects.equals(marketId, that.marketId);
    }
    @Override public int hashCode() { return Objects.hash(productId, marketId); }
}
