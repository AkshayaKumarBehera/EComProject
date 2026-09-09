package com.fashion.commerce.store.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** A delivery mode enabled on a Website — {@link WebsitePaymentMethod}'s own shape, for delivery. */
@Entity
@Table(name = "website_delivery_method")
public class WebsiteDeliveryMethod {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "website_id", nullable = false)
    private UUID websiteId;

    @Column(name = "delivery_mode_id", nullable = false)
    private UUID deliveryModeId;

    @Column(name = "display_order", nullable = false)
    private short displayOrder;

    @Column(name = "is_default", nullable = false)
    private boolean primary;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected WebsiteDeliveryMethod() {}

    public WebsiteDeliveryMethod(UUID websiteId, UUID deliveryModeId) {
        this.websiteId = websiteId;
        this.deliveryModeId = deliveryModeId;
    }

    public UUID getId() { return id; }
    public UUID getWebsiteId() { return websiteId; }
    public UUID getDeliveryModeId() { return deliveryModeId; }
    public short getDisplayOrder() { return displayOrder; }
    public boolean isPrimary() { return primary; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }

    public void setDisplayOrder(short displayOrder) { this.displayOrder = displayOrder; }
    public void makeDefault() { this.primary = true; }
    public void clearDefault() { this.primary = false; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
