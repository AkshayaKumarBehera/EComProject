package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.store.api.WebsiteStatus;
import jakarta.persistence.*;

import java.util.UUID;

/**
 * A customer-facing storefront belonging to a {@link Store}. A Store may
 * have more than one Website (see {@link com.fashion.commerce.store.api.WebsiteAdminService}'s
 * own javadoc) — this is deliberately not folded into Store itself the way
 * a single implicit storefront was before this migration.
 */
@Entity
@Table(name = "website")
public class Website extends BaseEntity {

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WebsiteStatus status = WebsiteStatus.DRAFT;

    @Column(name = "website_type", length = 40)
    private String websiteType;

    @Column(name = "domain", nullable = false, unique = true, length = 255)
    private String domain;

    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;

    @Column(name = "secure_url", length = 500)
    private String secureUrl;

    /** NULL means inherit from the store — see EffectiveCommerceConfigurationResolver. */
    @Column(name = "default_locale", length = 20)
    private String defaultLocale;

    /** NULL means inherit from the store — see EffectiveCommerceConfigurationResolver. */
    @Column(name = "default_currency", length = 3)
    private String defaultCurrency;

    @Column(name = "country", nullable = false, length = 2)
    private String country;

    @Column(name = "region", length = 80)
    private String region;

    @Column(name = "timezone", nullable = false, length = 40)
    private String timezone = "Asia/Kolkata";

    @Column(name = "contact_email", length = 255)
    private String contactEmail;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "logo_media_id")
    private UUID logoMediaId;

    @Column(name = "favicon_media_id")
    private UUID faviconMediaId;

    /**
     * This website's own theme, or null to inherit the store's.
     *
     * <p>Null is deliberate rather than a copy of the store's value: a copy
     * stops following the store the moment somebody rethemes it, and then two
     * websites that were meant to look alike quietly drift apart.
     */
    @Column(name = "theme_code", length = 40)
    private String themeCode;

    @Column(name = "seo_title", length = 255)
    private String seoTitle;

    @Column(name = "seo_description", length = 500)
    private String seoDescription;

    @Column(name = "checkout_enabled", nullable = false)
    private boolean checkoutEnabled = true;

    @Column(name = "guest_checkout_enabled", nullable = false)
    private boolean guestCheckoutEnabled = true;

    @Column(name = "customer_registration_enabled", nullable = false)
    private boolean customerRegistrationEnabled = true;

    /**
     * The market a request resolves to when nothing else selects one.
     *
     * <p>Duplicates {@code website_market.is_default} deliberately: a reader
     * holding a website reaches its default without scanning that website's
     * markets. The two are kept in step by {@code WebsiteMarketAdminService},
     * which is the only writer of either.
     */
    @Column(name = "default_market_id")
    private UUID defaultMarketId;

    /**
     * The channel this website serves — web, app, marketplace, kiosk.
     *
     * <p>On the Website rather than the Market because a channel is how a
     * customer reached the business, not where they are buying from. A shopper's
     * channel does not change because they switched country.
     */
    @Column(name = "channel_id")
    private UUID channelId;

    public UUID getDefaultMarketId() { return defaultMarketId; }
    public UUID getChannelId() { return channelId; }
    public void setChannelId(UUID channelId) { this.channelId = channelId; }
    public void setDefaultMarketId(UUID defaultMarketId) { this.defaultMarketId = defaultMarketId; }

    protected Website() {}

    public Website(UUID storeId, String code, String name, String domain, String baseUrl,
                   String defaultLocale, String defaultCurrency, String country) {
        this.storeId = storeId;
        this.code = code;
        this.name = name;
        this.domain = domain;
        this.baseUrl = baseUrl;
        this.defaultLocale = defaultLocale;
        this.defaultCurrency = defaultCurrency;
        this.country = country;
    }

    public UUID getStoreId() { return storeId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public WebsiteStatus getStatus() { return status; }
    public String getWebsiteType() { return websiteType; }
    public String getDomain() { return domain; }
    public String getBaseUrl() { return baseUrl; }
    public String getSecureUrl() { return secureUrl; }
    public String getDefaultLocale() { return defaultLocale; }
    public String getDefaultCurrency() { return defaultCurrency; }
    public String getCountry() { return country; }
    public String getRegion() { return region; }
    public String getTimezone() { return timezone; }
    public String getContactEmail() { return contactEmail; }
    public String getContactPhone() { return contactPhone; }
    public UUID getLogoMediaId() { return logoMediaId; }
    public UUID getFaviconMediaId() { return faviconMediaId; }
    public String getThemeCode() { return themeCode; }
    public String getSeoTitle() { return seoTitle; }
    public String getSeoDescription() { return seoDescription; }
    public boolean isCheckoutEnabled() { return checkoutEnabled; }
    public boolean isGuestCheckoutEnabled() { return guestCheckoutEnabled; }
    public boolean isCustomerRegistrationEnabled() { return customerRegistrationEnabled; }

    public void rename(String name) { this.name = name; }
    public void setWebsiteType(String websiteType) { this.websiteType = websiteType; }
    public void setDomain(String domain) { this.domain = domain; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public void setSecureUrl(String secureUrl) { this.secureUrl = secureUrl; }
    public void setDefaultLocale(String defaultLocale) { this.defaultLocale = defaultLocale; }
    public void setDefaultCurrency(String defaultCurrency) { this.defaultCurrency = defaultCurrency; }
    public void setCountry(String country) { this.country = country; }
    public void setRegion(String region) { this.region = region; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public void setLogoMediaId(UUID logoMediaId) { this.logoMediaId = logoMediaId; }
    public void setFaviconMediaId(UUID faviconMediaId) { this.faviconMediaId = faviconMediaId; }
    public void setThemeCode(String themeCode) { this.themeCode = themeCode; }
    public void setSeoTitle(String seoTitle) { this.seoTitle = seoTitle; }
    public void setSeoDescription(String seoDescription) { this.seoDescription = seoDescription; }
    public void setCheckoutEnabled(boolean checkoutEnabled) { this.checkoutEnabled = checkoutEnabled; }
    public void setGuestCheckoutEnabled(boolean guestCheckoutEnabled) { this.guestCheckoutEnabled = guestCheckoutEnabled; }
    public void setCustomerRegistrationEnabled(boolean customerRegistrationEnabled) {
        this.customerRegistrationEnabled = customerRegistrationEnabled;
    }

    public void changeStatus(WebsiteStatus status) { this.status = status; }
}
