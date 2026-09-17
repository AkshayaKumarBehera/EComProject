package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A warehouse that sources this market, and in what order. Higher priority sources first.
 *
 * <p>The target is held as a bare id, never as a JPA association: the store
 * module depends only on {@code shared}, so it cannot reference another
 * module's entity type.
 */
@Entity
@Table(name = "website_market_warehouse")
public class WebsiteMarketWarehouse {
    @EmbeddedId private WebsiteMarketWarehouseId id;
    @Column(name = "enabled", nullable = false) private boolean enabled = true;
    @Column(name = "fulfillment_priority", nullable = false) private short fulfillmentPriority;

    protected WebsiteMarketWarehouse() {}
    public WebsiteMarketWarehouse(WebsiteMarketWarehouseId id) { this.id = id; }

    public WebsiteMarketWarehouseId getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public short getFulfillmentPriority() { return fulfillmentPriority; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setFulfillmentPriority(short fulfillmentPriority) { this.fulfillmentPriority = fulfillmentPriority; }
}
