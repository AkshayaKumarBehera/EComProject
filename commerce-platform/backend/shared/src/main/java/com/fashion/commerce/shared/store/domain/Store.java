package com.fashion.commerce.shared.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A sales channel / storefront brand — never a physical location, which is
 * {@code warehouse}'s job (see the V1 migration's own note on that split).
 *
 * <p>{@link com.fashion.commerce.shared.store.StoreDirectory} stays the
 * read path every request-serving module uses; this entity exists only for
 * the admin write path (see {@code StoreAdminService}), which is why it is
 * not the thing {@code StoreDirectory} itself exposes. Only the fields an
 * admin screen edits are mapped here — the schema carries a good deal more
 * (COD policy, checkout flags, merchant routing) that a later "system
 * configuration" screen can map when it needs them, not ahead of one.
 */
@Entity
@Table(name = "store")
public class Store extends BaseEntity {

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
    private boolean active = true;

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

    public void rename(String name) { this.name = name; }
    public void setCountry(String country) { this.country = country; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public void setReturnWindowDays(int days) { this.returnWindowDays = days; }

    public void activate() { this.active = true; }
    public void deactivate() { this.active = false; }
}
