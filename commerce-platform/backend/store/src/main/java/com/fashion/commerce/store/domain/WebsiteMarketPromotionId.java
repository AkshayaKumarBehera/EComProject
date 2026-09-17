package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class WebsiteMarketPromotionId implements Serializable {
    @Column(name = "website_market_id", nullable = false) private UUID websiteMarketId;
    @Column(name = "promotion_id", nullable = false) private UUID promotionId;

    protected WebsiteMarketPromotionId() {}

    public WebsiteMarketPromotionId(UUID websiteMarketId, UUID promotionId) {
        this.websiteMarketId = websiteMarketId;
        this.promotionId = promotionId;
    }

    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getPromotionId() { return promotionId; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof WebsiteMarketPromotionId that
            && Objects.equals(websiteMarketId, that.websiteMarketId)
            && Objects.equals(promotionId, that.promotionId);
    }
    @Override public int hashCode() { return Objects.hash(websiteMarketId, promotionId); }
}
