package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class WebsiteMarketWarehouseId implements Serializable {
    @Column(name = "website_market_id", nullable = false) private UUID websiteMarketId;
    @Column(name = "warehouse_id", nullable = false) private UUID warehouseId;

    protected WebsiteMarketWarehouseId() {}

    public WebsiteMarketWarehouseId(UUID websiteMarketId, UUID warehouseId) {
        this.websiteMarketId = websiteMarketId;
        this.warehouseId = warehouseId;
    }

    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getWarehouseId() { return warehouseId; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof WebsiteMarketWarehouseId that
            && Objects.equals(websiteMarketId, that.websiteMarketId)
            && Objects.equals(warehouseId, that.warehouseId);
    }
    @Override public int hashCode() { return Objects.hash(websiteMarketId, warehouseId); }
}
