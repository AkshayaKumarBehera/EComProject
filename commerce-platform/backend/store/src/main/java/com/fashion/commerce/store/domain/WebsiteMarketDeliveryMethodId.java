package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class WebsiteMarketDeliveryMethodId implements Serializable {
    @Column(name = "website_market_id", nullable = false) private UUID websiteMarketId;
    @Column(name = "delivery_mode_id", nullable = false) private UUID deliveryModeId;

    protected WebsiteMarketDeliveryMethodId() {}

    public WebsiteMarketDeliveryMethodId(UUID websiteMarketId, UUID deliveryModeId) {
        this.websiteMarketId = websiteMarketId;
        this.deliveryModeId = deliveryModeId;
    }

    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getDeliveryModeId() { return deliveryModeId; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof WebsiteMarketDeliveryMethodId that
            && Objects.equals(websiteMarketId, that.websiteMarketId)
            && Objects.equals(deliveryModeId, that.deliveryModeId);
    }
    @Override public int hashCode() { return Objects.hash(websiteMarketId, deliveryModeId); }
}
