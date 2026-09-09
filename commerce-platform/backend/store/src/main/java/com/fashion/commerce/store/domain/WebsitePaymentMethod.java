package com.fashion.commerce.store.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** A merchant account enabled on a Website — {@code store_merchant_account}'s own
 *  ordered/enabled/default shape, one level down at the Website. */
@Entity
@Table(name = "website_payment_method")
public class WebsitePaymentMethod {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "website_id", nullable = false)
    private UUID websiteId;

    @Column(name = "merchant_account_id", nullable = false)
    private UUID merchantAccountId;

    @Column(name = "display_order", nullable = false)
    private short displayOrder;

    @Column(name = "is_default", nullable = false)
    private boolean primary;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected WebsitePaymentMethod() {}

    public WebsitePaymentMethod(UUID websiteId, UUID merchantAccountId) {
        this.websiteId = websiteId;
        this.merchantAccountId = merchantAccountId;
    }

    public UUID getId() { return id; }
    public UUID getWebsiteId() { return websiteId; }
    public UUID getMerchantAccountId() { return merchantAccountId; }
    public short getDisplayOrder() { return displayOrder; }
    public boolean isPrimary() { return primary; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }

    public void setDisplayOrder(short displayOrder) { this.displayOrder = displayOrder; }
    public void makeDefault() { this.primary = true; }
    public void clearDefault() { this.primary = false; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
