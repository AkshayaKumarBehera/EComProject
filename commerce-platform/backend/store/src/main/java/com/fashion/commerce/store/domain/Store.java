package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A sales channel / storefront brand — never a physical location, which is
 * {@code warehouse}'s job (see the V1 migration's own note on that split).
 *
 * <p>{@link com.fashion.commerce.store.api.StoreDirectory} stays the
 * read path every request-serving module uses; this entity exists only for
 * the admin write path (see {@code StoreAdminService}), which is why it is
 * not the thing {@code StoreDirectory} itself exposes. General fields
 * (code/name/locale/currency/country/timezone/return window) were mapped
 * from the start; the Tax and Configuration groups (V5, V19) are mapped as
 * of Phase 5 of Store Management — this is that "later 'system
 * configuration' screen" this class's own comment once deferred to.
 */
@Entity
@Table(name = "store")
public class Store extends BaseEntity {

    /** Commercial tenant root; physical locations remain separate StoreLocation rows. */
    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "default_locale", nullable = false, length = 20)
    private String defaultLocale;

    @Column(name = "default_currency", nullable = false, length = 3)
    private String defaultCurrency;

    @Column(name = "country", nullable = false, length = 2)
    private String country = "IN";

    @Column(name = "timezone", nullable = false, length = 40)
    private String timezone = "Asia/Kolkata";

    @Column(name = "return_window_days", nullable = false)
    private int returnWindowDays = 7;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StoreStatus status = StoreStatus.DRAFT;

    /**
     * The storefront token set this store renders — a code matching a
     * {@code theme/<code>/tokens.scss} in the storefront bundle, never a colour.
     * Design values stay with the components that consume them.
     */
    @Column(name = "theme_code", nullable = false, length = 40)
    private String themeCode = "kala";

    /**
     * The first path segment that selects this store. Null means the store has
     * no storefront URL of its own — a marketplace-only or call-centre store is
     * a real case, not an oversight.
     */
    @Column(name = "url_path", length = 40)
    private String urlPath;

    /** The store a bare "/" resolves to; at most one, enforced by partial index. */
    @Column(name = "is_default", nullable = false)
    private boolean defaultSite;

    // ------------------------------------------------------------------ tax

    @Column(name = "net_pricing", nullable = false)
    private boolean netPricing = false;

    @Column(name = "external_tax_enabled", nullable = false)
    private boolean externalTaxEnabled = false;

    @Column(name = "tax_estimation_enabled", nullable = false)
    private boolean taxEstimationEnabled = false;

    // ------------------------------------------------------------ checkout/configuration

    @Column(name = "order_process_code", nullable = false, length = 60)
    private String orderProcessCode = "default-order-process";

    @Column(name = "return_process_code", nullable = false, length = 60)
    private String returnProcessCode = "default-return-process";

    @Column(name = "cod_enabled", nullable = false)
    private boolean codEnabled = true;

    @Column(name = "cod_surcharge", nullable = false, precision = 19, scale = 4)
    private BigDecimal codSurcharge = BigDecimal.ZERO;

    @Column(name = "cod_max_order_value", precision = 19, scale = 4)
    private BigDecimal codMaxOrderValue;

    @Column(name = "customer_allowed_to_ignore_suggestions", nullable = false)
    private boolean customerAllowedToIgnoreSuggestions = false;

    @Column(name = "captcha_check_enabled", nullable = false)
    private boolean captchaCheckEnabled = false;

    @Column(name = "express_checkout_enabled", nullable = false)
    private boolean expressCheckoutEnabled = false;

    @Column(name = "checkout_flow_group", length = 60)
    private String checkoutFlowGroup;

    @Column(name = "pickup_in_store_mode", nullable = false, length = 20)
    private String pickupInStoreMode = "DISABLED";

    @Column(name = "requested_retrieval_date_enabled", nullable = false)
    private boolean requestedRetrievalDateEnabled = false;

    protected Store() {}

    public Store(String code, String name, String defaultLocale, String defaultCurrency) {
        this.code = code;
        this.name = name;
        this.defaultLocale = defaultLocale;
        this.defaultCurrency = defaultCurrency;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDefaultLocale() { return defaultLocale; }
    public String getDefaultCurrency() { return defaultCurrency; }
    public String getCountry() { return country; }
    public String getTimezone() { return timezone; }
    public int getReturnWindowDays() { return returnWindowDays; }
    public boolean isActive() { return active; }
    public StoreStatus getStatus() { return status; }
    public UUID getOrganizationId() { return organizationId; }
    public void assignOrganization(UUID organizationId) { this.organizationId = organizationId; }

    public String getUrlPath() { return urlPath; }
    public boolean isDefaultSite() { return defaultSite; }
    /** Blank clears the path, which un-publishes the store's URL rather than leaving a stale one. */
    public void setUrlPath(String v) {
        this.urlPath = (v == null || v.isBlank()) ? null : v.trim().toLowerCase();
    }

    public String getThemeCode() { return themeCode; }
    /** Blank leaves the current theme rather than rendering an unstyled storefront. */
    public void setThemeCode(String v) { if (v != null && !v.isBlank()) this.themeCode = v.trim(); }

    public void rename(String name) { this.name = name; }
    public void setCountry(String country) { this.country = country; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public void setReturnWindowDays(int days) { this.returnWindowDays = days; }

    public void changeStatus(StoreStatus next) {
        if (next == status) return;
        if (status == StoreStatus.ARCHIVED && next != StoreStatus.ARCHIVED) {
            throw BusinessException.conflict("store.archived", "An archived store cannot be reopened");
        }
        if (status == StoreStatus.DRAFT && next == StoreStatus.INACTIVE) {
            throw BusinessException.conflict("store.invalid_status", "A draft store cannot be deactivated");
        }
        if (next == StoreStatus.DRAFT && status != StoreStatus.DRAFT) {
            throw BusinessException.conflict("store.invalid_status", "A store cannot return to draft");
        }
        this.status = next;
        this.active = next == StoreStatus.ACTIVE;
    }

    public void activate() { changeStatus(StoreStatus.ACTIVE); }
    public void deactivate() { changeStatus(StoreStatus.INACTIVE); }

    // ------------------------------------------------------------------ tax

    public boolean isNetPricing() { return netPricing; }
    public boolean isExternalTaxEnabled() { return externalTaxEnabled; }
    public boolean isTaxEstimationEnabled() { return taxEstimationEnabled; }

    public void setNetPricing(boolean v) { this.netPricing = v; }
    public void setExternalTaxEnabled(boolean v) { this.externalTaxEnabled = v; }
    public void setTaxEstimationEnabled(boolean v) { this.taxEstimationEnabled = v; }

    // ------------------------------------------------------------ checkout/configuration

    public String getOrderProcessCode() { return orderProcessCode; }
    public String getReturnProcessCode() { return returnProcessCode; }
    public boolean isCodEnabled() { return codEnabled; }
    public BigDecimal getCodSurcharge() { return codSurcharge; }
    public BigDecimal getCodMaxOrderValue() { return codMaxOrderValue; }
    public boolean isCustomerAllowedToIgnoreSuggestions() { return customerAllowedToIgnoreSuggestions; }
    public boolean isCaptchaCheckEnabled() { return captchaCheckEnabled; }
    public boolean isExpressCheckoutEnabled() { return expressCheckoutEnabled; }
    public String getCheckoutFlowGroup() { return checkoutFlowGroup; }
    public String getPickupInStoreMode() { return pickupInStoreMode; }
    public boolean isRequestedRetrievalDateEnabled() { return requestedRetrievalDateEnabled; }

    public void setOrderProcessCode(String v) { if (v != null && !v.isBlank()) this.orderProcessCode = v; }
    public void setReturnProcessCode(String v) { if (v != null && !v.isBlank()) this.returnProcessCode = v; }
    public void setCodEnabled(boolean v) { this.codEnabled = v; }
    public void setCodSurcharge(BigDecimal v) { this.codSurcharge = v == null ? BigDecimal.ZERO : v; }
    public void setCodMaxOrderValue(BigDecimal v) { this.codMaxOrderValue = v; }
    public void setCustomerAllowedToIgnoreSuggestions(boolean v) { this.customerAllowedToIgnoreSuggestions = v; }
    public void setCaptchaCheckEnabled(boolean v) { this.captchaCheckEnabled = v; }
    public void setExpressCheckoutEnabled(boolean v) { this.expressCheckoutEnabled = v; }
    public void setCheckoutFlowGroup(String v) { this.checkoutFlowGroup = (v == null || v.isBlank()) ? null : v; }
    public void setPickupInStoreMode(String v) { if (v != null && !v.isBlank()) this.pickupInStoreMode = v; }
    public void setRequestedRetrievalDateEnabled(boolean v) { this.requestedRetrievalDateEnabled = v; }
}
