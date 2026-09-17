package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

/** Configuration boundary joining one reusable Market to one Website. */
@Entity
@Table(name = "website_market")
public class WebsiteMarket extends BaseEntity {

    @Column(name = "website_id", nullable = false) private UUID websiteId;
    @Column(name = "market_id", nullable = false) private UUID marketId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WebsiteMarketStatus status = WebsiteMarketStatus.DRAFT;

    @Column(name = "is_default", nullable = false) private boolean primary;
    @Column(name = "default_currency", length = 3) private String defaultCurrency;
    @Column(name = "default_locale", length = 20) private String defaultLanguage;

    protected WebsiteMarket() {}

    public WebsiteMarket(UUID websiteId, UUID marketId) {
        this.websiteId = websiteId;
        this.marketId = marketId;
    }

    public UUID getWebsiteId() { return websiteId; }
    public UUID getMarketId() { return marketId; }
    public WebsiteMarketStatus getStatus() { return status; }
    public boolean isPrimary() { return primary; }
    public String getDefaultCurrency() { return defaultCurrency; }
    public String getDefaultLanguage() { return defaultLanguage; }

    public void configure(String defaultCurrency, String defaultLanguage) {
        this.defaultCurrency = normalize(defaultCurrency, true);
        this.defaultLanguage = normalize(defaultLanguage, false);
    }

    public void setPrimary(boolean primary) { this.primary = primary; }

    public void changeStatus(WebsiteMarketStatus next) {
        if (next == status) return;
        if (status == WebsiteMarketStatus.ARCHIVED) {
            throw BusinessException.conflict("website_market.archived",
                "An archived Website Market cannot be reopened");
        }
        if (next == WebsiteMarketStatus.DRAFT) {
            throw BusinessException.conflict("website_market.invalid_status",
                "A Website Market cannot return to draft");
        }
        if (status == WebsiteMarketStatus.DRAFT && next == WebsiteMarketStatus.INACTIVE) {
            throw BusinessException.conflict("website_market.invalid_status",
                "A draft Website Market cannot be deactivated");
        }
        status = next;
    }

    private static String normalize(String value, boolean uppercase) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim();
        return uppercase ? normalized.toUpperCase() : normalized;
    }
}
