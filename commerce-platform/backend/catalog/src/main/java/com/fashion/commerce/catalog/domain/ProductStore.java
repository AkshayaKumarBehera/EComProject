package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Per-store publication state.
 *
 * <p>Visibility is a join row rather than a flag on the product because the same
 * style is routinely live on one brand's storefront and withheld from another —
 * a single {@code approvalStatus} column, which is how SAP models it, cannot
 * express that without duplicating the catalogue per site.
 */
@Entity
@Table(name = "product_store")
@IdClass(ProductStore.Key.class)
public class ProductStore {

    @Id @Column(name = "product_id", nullable = false) private UUID productId;
    @Id @Column(name = "store_id",   nullable = false) private UUID storeId;

    @Column(name = "visible", nullable = false) private boolean visible;
    @Column(name = "published_at")              private Instant publishedAt;

    protected ProductStore() {}

    public ProductStore(UUID productId, UUID storeId) {
        this.productId = productId;
        this.storeId = storeId;
    }

    public UUID getProductId() { return productId; }
    public UUID getStoreId()   { return storeId; }
    public boolean isVisible() { return visible; }
    public Instant getPublishedAt() { return publishedAt; }

    public void publish() {
        this.visible = true;
        // First publication is the one that counts: re-publishing after a
        // correction should not reset "new in" sorting or the SEO signal.
        if (this.publishedAt == null) this.publishedAt = Instant.now();
    }

    public void unpublish() { this.visible = false; }

    public static class Key implements Serializable {
        private UUID productId;
        private UUID storeId;

        public Key() {}
        public Key(UUID productId, UUID storeId) {
            this.productId = productId; this.storeId = storeId;
        }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key k)) return false;
            return Objects.equals(productId, k.productId) && Objects.equals(storeId, k.storeId);
        }
        @Override public int hashCode() { return Objects.hash(productId, storeId); }
    }
}
