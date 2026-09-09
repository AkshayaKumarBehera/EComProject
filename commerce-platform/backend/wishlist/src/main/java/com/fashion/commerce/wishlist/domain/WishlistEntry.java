package com.fashion.commerce.wishlist.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One saved product.
 *
 * <p>{@code variantId} is nullable on purpose: someone saves a kurta they like
 * before deciding on a size, and forcing a variant at save time turns a one-tap
 * action into a decision. The schema clears it if that variant is later
 * withdrawn, so the product stays saved.
 */
@Entity
@Table(name = "wishlist_entry")
public class WishlistEntry {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wishlist_id", nullable = false)
    private Wishlist wishlist;

    @Column(name = "product_id", nullable = false) private UUID productId;
    @Column(name = "variant_id")                   private UUID variantId;
    @Column(name = "added_at", nullable = false, updatable = false) private Instant addedAt;

    protected WishlistEntry() {}

    WishlistEntry(Wishlist wishlist, UUID productId, UUID variantId) {
        this.wishlist = wishlist;
        this.productId = productId;
        this.variantId = variantId;
    }

    @PrePersist void stamp() { if (addedAt == null) addedAt = Instant.now(); }

    public UUID getId() { return id; }
    public Wishlist getWishlist() { return wishlist; }
    public UUID getProductId() { return productId; }
    public UUID getVariantId() { return variantId; }
    public Instant getAddedAt() { return addedAt; }
}
