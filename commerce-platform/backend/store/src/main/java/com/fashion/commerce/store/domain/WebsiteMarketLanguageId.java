package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class WebsiteMarketLanguageId implements Serializable {
    @Column(name = "website_market_id", nullable = false) private UUID websiteMarketId;
    @Column(name = "locale", nullable = false, length = 20) private String locale;

    protected WebsiteMarketLanguageId() {}

    public WebsiteMarketLanguageId(UUID websiteMarketId, String locale) {
        this.websiteMarketId = websiteMarketId;
        this.locale = locale.trim();
    }

    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public String getLocale() { return locale; }

    @Override public boolean equals(Object other) {
        return this == other || other instanceof WebsiteMarketLanguageId that
            && Objects.equals(websiteMarketId, that.websiteMarketId)
            && Objects.equals(locale, that.locale);
    }
    @Override public int hashCode() { return Objects.hash(websiteMarketId, locale); }
}
