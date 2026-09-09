package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Per-website publication state — {@link ProductStore}'s own shape, one level
 * down: a Store's catalog visibility is shared platform-wide, while a
 * Website's is its own, since two websites on the same Store routinely carry
 * different assortments (e.g. a wholesale site vs. a retail site).
 */
@Entity
@Table(name = "product_website")
@IdClass(ProductWebsite.Key.class)
public class ProductWebsite {

    @Id @Column(name = "product_id", nullable = false) private UUID productId;
    @Id @Column(name = "website_id", nullable = false) private UUID websiteId;

    @Column(name = "visible", nullable = false) private boolean visible;
    @Column(name = "published_at")              private Instant publishedAt;

    protected ProductWebsite() {}

    public ProductWebsite(UUID productId, UUID websiteId) {
        this.productId = productId;
        this.websiteId = websiteId;
    }

    public UUID getProductId() { return productId; }
    public UUID getWebsiteId() { return websiteId; }
    public boolean isVisible() { return visible; }
    public Instant getPublishedAt() { return publishedAt; }

    public void publish() {
        this.visible = true;
        if (this.publishedAt == null) this.publishedAt = Instant.now();
    }

    public void unpublish() { this.visible = false; }

    public static class Key implements Serializable {
        private UUID productId;
        private UUID websiteId;

        public Key() {}
        public Key(UUID productId, UUID websiteId) {
            this.productId = productId; this.websiteId = websiteId;
        }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key k)) return false;
            return Objects.equals(productId, k.productId) && Objects.equals(websiteId, k.websiteId);
        }
        @Override public int hashCode() { return Objects.hash(productId, websiteId); }
    }
}
