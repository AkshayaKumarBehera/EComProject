package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.MarketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.Locale;

/** Reusable commercial/geographical definition; never Website-specific configuration. */
@Entity
@Table(name = "market")
public class Market extends BaseEntity {

    @Column(name = "code", nullable = false, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MarketStatus status = MarketStatus.DRAFT;

    @Column(name = "country", length = 2)
    private String defaultCountry;

    @Column(name = "default_currency", length = 3)
    private String defaultCurrency;

    @Column(name = "default_locale", length = 20)
    private String defaultLanguage;

    @Column(name = "timezone", length = 40)
    private String timezone;

    /** V2 storefront path retained while Website/Host resolution is introduced. */
    @Column(name = "url_prefix", nullable = false, length = 60)
    private String urlPrefix;

    /** Compatibility projection for V2 readers; status is the admin lifecycle source. */
    @Column(name = "active", nullable = false)
    private boolean active;

    protected Market() {}

    public Market(String code, String name) {
        this.code = code.trim().toUpperCase();
        this.name = name.trim();
        this.urlPrefix = code.trim().toLowerCase(Locale.ROOT);
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public MarketStatus getStatus() { return status; }
    public String getDefaultCountry() { return defaultCountry; }
    public String getDefaultCurrency() { return defaultCurrency; }
    public String getDefaultLanguage() { return defaultLanguage; }
    public String getTimezone() { return timezone; }
    public String getUrlPrefix() { return urlPrefix; }
    public boolean isActive() { return active; }

    public void update(String name, String defaultCountry, String defaultCurrency,
                       String defaultLanguage, String timezone) {
        this.name = name.trim();
        this.defaultCountry = normalize(defaultCountry, true);
        this.defaultCurrency = normalize(defaultCurrency, true);
        this.defaultLanguage = normalize(defaultLanguage, false);
        this.timezone = blankToNull(timezone);
    }

    public void setDefaultCountry(String country) {
        this.defaultCountry = normalize(country, true);
    }

    public void changeStatus(MarketStatus next) {
        if (next == status) return;
        if (status == MarketStatus.ARCHIVED) {
            throw BusinessException.conflict("market.archived", "An archived Market cannot be reopened");
        }
        if (next == MarketStatus.DRAFT) {
            throw BusinessException.conflict("market.invalid_status", "A Market cannot return to draft");
        }
        if (status == MarketStatus.DRAFT && next == MarketStatus.INACTIVE) {
            throw BusinessException.conflict("market.invalid_status", "A draft Market cannot be deactivated");
        }
        status = next;
        active = next == MarketStatus.ACTIVE;
    }

    private static String normalize(String value, boolean uppercase) {
        String normalized = blankToNull(value);
        return normalized == null || !uppercase ? normalized : normalized.toUpperCase();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
