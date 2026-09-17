package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class WebsiteMarketCurrencyId implements Serializable {
    @Column(name = "website_market_id", nullable = false) private UUID websiteMarketId;
    @Column(name = "currency", nullable = false, length = 3) private String currency;

    protected WebsiteMarketCurrencyId() {}

    public WebsiteMarketCurrencyId(UUID websiteMarketId, String currency) {
        this.websiteMarketId = websiteMarketId;
        this.currency = currency.trim().toUpperCase();
    }

    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public String getCurrency() { return currency; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof WebsiteMarketCurrencyId that
            && Objects.equals(websiteMarketId, that.websiteMarketId)
            && Objects.equals(currency, that.currency);
    }
    @Override public int hashCode() { return Objects.hash(websiteMarketId, currency); }
}
