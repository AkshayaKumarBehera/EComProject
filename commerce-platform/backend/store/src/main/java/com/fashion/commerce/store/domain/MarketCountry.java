package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "market_country")
public class MarketCountry {
    @EmbeddedId private MarketCountryId id;

    @Column(name = "is_default", nullable = false)
    private boolean primary;

    protected MarketCountry() {}

    public MarketCountry(MarketCountryId id) { this.id = id; }

    public MarketCountryId getId() { return id; }
    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}
