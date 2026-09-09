package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.store.api.StoreChannelStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

/** See {@code StoreChannelService}'s own javadoc for why this is distinct from Website. */
@Entity
@Table(name = "store_channel")
public class StoreChannel extends BaseEntity {

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "code", nullable = false, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "channel_type", nullable = false, length = 40)
    private String channelType;

    @Column(name = "domain", length = 255)
    private String domain;

    @Column(name = "base_url", length = 500)
    private String baseUrl;

    @Column(name = "locale", length = 20)
    private String locale;

    @Column(name = "currency", length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StoreChannelStatus status = StoreChannelStatus.ACTIVE;

    @Column(name = "is_primary", nullable = false)
    private boolean primary = false;

    @Column(name = "customer_facing", nullable = false)
    private boolean customerFacing = true;

    protected StoreChannel() {}

    public StoreChannel(UUID storeId, String code, String name, String channelType) {
        this.storeId = storeId;
        this.code = code;
        this.name = name;
        this.channelType = channelType;
    }

    public UUID getStoreId() { return storeId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getChannelType() { return channelType; }
    public String getDomain() { return domain; }
    public String getBaseUrl() { return baseUrl; }
    public String getLocale() { return locale; }
    public String getCurrency() { return currency; }
    public StoreChannelStatus getStatus() { return status; }
    public boolean isPrimary() { return primary; }
    public boolean isCustomerFacing() { return customerFacing; }

    public void rename(String name) { this.name = name; }
    public void setChannelType(String v) { this.channelType = v; }
    public void setDomain(String v) { this.domain = v; }
    public void setBaseUrl(String v) { this.baseUrl = v; }
    public void setLocale(String v) { this.locale = v; }
    public void setCurrency(String v) { this.currency = v; }
    public void setCustomerFacing(boolean v) { this.customerFacing = v; }
    public void setPrimary(boolean primary) { this.primary = primary; }
    public void changeStatus(StoreChannelStatus status) { this.status = status; }
}
