package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "website_market_currency")
public class WebsiteMarketCurrency {
    @EmbeddedId private WebsiteMarketCurrencyId id;
    @Column(name = "enabled", nullable = false) private boolean enabled = true;
    @Column(name = "is_default", nullable = false) private boolean primary;

    protected WebsiteMarketCurrency() {}
    public WebsiteMarketCurrency(WebsiteMarketCurrencyId id) { this.id = id; }

    public WebsiteMarketCurrencyId getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public boolean isPrimary() { return primary; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}
