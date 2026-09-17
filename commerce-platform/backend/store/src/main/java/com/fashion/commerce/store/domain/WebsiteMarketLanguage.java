package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "website_market_language")
public class WebsiteMarketLanguage {
    @EmbeddedId private WebsiteMarketLanguageId id;
    @Column(name = "enabled", nullable = false) private boolean enabled = true;
    @Column(name = "is_default", nullable = false) private boolean primary;

    protected WebsiteMarketLanguage() {}
    public WebsiteMarketLanguage(WebsiteMarketLanguageId id) { this.id = id; }

    public WebsiteMarketLanguageId getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public boolean isPrimary() { return primary; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}
