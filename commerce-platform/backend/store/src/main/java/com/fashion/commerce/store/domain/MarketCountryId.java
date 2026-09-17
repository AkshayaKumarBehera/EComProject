package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class MarketCountryId implements Serializable {
    @Column(name = "market_id", nullable = false) private UUID marketId;
    @Column(name = "country_code", nullable = false, length = 2) private String countryCode;

    protected MarketCountryId() {}

    public MarketCountryId(UUID marketId, String countryCode) {
        this.marketId = marketId;
        this.countryCode = countryCode.trim().toUpperCase();
    }

    public UUID getMarketId() { return marketId; }
    public String getCountryCode() { return countryCode; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof MarketCountryId that
            && Objects.equals(marketId, that.marketId) && Objects.equals(countryCode, that.countryCode);
    }

    @Override public int hashCode() { return Objects.hash(marketId, countryCode); }
}
