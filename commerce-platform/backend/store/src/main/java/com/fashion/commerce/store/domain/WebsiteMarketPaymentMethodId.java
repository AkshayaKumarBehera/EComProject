package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class WebsiteMarketPaymentMethodId implements Serializable {
    @Column(name = "website_market_id", nullable = false) private UUID websiteMarketId;
    @Column(name = "merchant_account_id", nullable = false) private UUID merchantAccountId;

    protected WebsiteMarketPaymentMethodId() {}

    public WebsiteMarketPaymentMethodId(UUID websiteMarketId, UUID merchantAccountId) {
        this.websiteMarketId = websiteMarketId;
        this.merchantAccountId = merchantAccountId;
    }

    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getMerchantAccountId() { return merchantAccountId; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof WebsiteMarketPaymentMethodId that
            && Objects.equals(websiteMarketId, that.websiteMarketId)
            && Objects.equals(merchantAccountId, that.merchantAccountId);
    }
    @Override public int hashCode() { return Objects.hash(websiteMarketId, merchantAccountId); }
}
