package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A physical or operational location — address, geo, hours, contact — as
 * distinct from {@code warehouse} (stock/fulfillment). A retail outlet that
 * also fulfills orders is both a {@code StoreLocation} row and a
 * {@code warehouse} row with {@code warehouse_type='RETAIL_STORE'}; the two
 * are linked by an operator, not a shared table, since address/geo and
 * inventory-fulfillment are genuinely different concerns that happen to
 * often describe the same building (see V24's own migration comment).
 */
@Entity
@Table(name = "store_location")
public class StoreLocation extends BaseEntity {

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "code", nullable = false, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "address_line1", nullable = false, length = 255)
    private String addressLine1;

    @Column(name = "address_line2", length = 255)
    private String addressLine2;

    @Column(name = "city", nullable = false, length = 120)
    private String city;

    @Column(name = "region", length = 120)
    private String region;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(name = "country", nullable = false, length = 2)
    private String country;

    @Column(name = "contact_name", length = 120)
    private String contactName;

    @Column(name = "contact_email", length = 255)
    private String contactEmail;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "timezone", nullable = false, length = 40)
    private String timezone = "Asia/Kolkata";

    @Column(name = "location_type", nullable = false, length = 40)
    private String locationType = "STORE";

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "is_primary", nullable = false)
    private boolean primary = false;

    protected StoreLocation() {}

    public StoreLocation(UUID storeId, String code, String name, String addressLine1, String city,
                         String country) {
        this.storeId = storeId;
        this.code = code;
        this.name = name;
        this.addressLine1 = addressLine1;
        this.city = city;
        this.country = country;
    }

    public UUID getStoreId() { return storeId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getAddressLine1() { return addressLine1; }
    public String getAddressLine2() { return addressLine2; }
    public String getCity() { return city; }
    public String getRegion() { return region; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
    public String getContactName() { return contactName; }
    public String getContactEmail() { return contactEmail; }
    public String getContactPhone() { return contactPhone; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getTimezone() { return timezone; }
    public String getLocationType() { return locationType; }
    public boolean isActive() { return active; }
    public boolean isPrimary() { return primary; }

    public void rename(String name) { this.name = name; }
    public void setAddressLine1(String v) { this.addressLine1 = v; }
    public void setAddressLine2(String v) { this.addressLine2 = v; }
    public void setCity(String v) { this.city = v; }
    public void setRegion(String v) { this.region = v; }
    public void setPostalCode(String v) { this.postalCode = v; }
    public void setCountry(String v) { this.country = v; }
    public void setContactName(String v) { this.contactName = v; }
    public void setContactEmail(String v) { this.contactEmail = v; }
    public void setContactPhone(String v) { this.contactPhone = v; }
    public void setLatitude(BigDecimal v) { this.latitude = v; }
    public void setLongitude(BigDecimal v) { this.longitude = v; }
    public void setTimezone(String v) { if (v != null && !v.isBlank()) this.timezone = v; }
    public void setLocationType(String v) { if (v != null && !v.isBlank()) this.locationType = v; }
    public void setActive(boolean active) { this.active = active; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}
