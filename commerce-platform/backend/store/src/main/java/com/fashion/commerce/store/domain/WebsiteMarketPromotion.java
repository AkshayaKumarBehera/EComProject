package com.fashion.commerce.store.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A promotion assigned to this market. Assignment, never duplication.
 *
 * <p>The target is held as a bare id, never as a JPA association: the store
 * module depends only on {@code shared}, so it cannot reference another
 * module's entity type.
 */
@Entity
@Table(name = "website_market_promotion")
public class WebsiteMarketPromotion {
    @EmbeddedId private WebsiteMarketPromotionId id;
    @Column(name = "enabled", nullable = false) private boolean enabled = true;
    @Column(name = "priority", nullable = false) private short priority;

    protected WebsiteMarketPromotion() {}
    public WebsiteMarketPromotion(WebsiteMarketPromotionId id) { this.id = id; }

    public WebsiteMarketPromotionId getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public short getPriority() { return priority; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setPriority(short priority) { this.priority = priority; }
}
