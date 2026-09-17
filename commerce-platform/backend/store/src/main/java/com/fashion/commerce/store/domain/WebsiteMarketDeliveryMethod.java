package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A delivery method this market offers, overriding the website set.
 *
 * <p>The target is held as a bare id, never as a JPA association: the store
 * module depends only on {@code shared}, so it cannot reference another
 * module's entity type.
 */
@Entity
@Table(name = "website_market_delivery_method")
public class WebsiteMarketDeliveryMethod {
    @EmbeddedId private WebsiteMarketDeliveryMethodId id;
    @Column(name = "enabled", nullable = false) private boolean enabled = true;
    @Column(name = "display_order", nullable = false) private short displayOrder;

    protected WebsiteMarketDeliveryMethod() {}
    public WebsiteMarketDeliveryMethod(WebsiteMarketDeliveryMethodId id) { this.id = id; }

    public WebsiteMarketDeliveryMethodId getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public short getDisplayOrder() { return displayOrder; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setDisplayOrder(short displayOrder) { this.displayOrder = displayOrder; }
}
