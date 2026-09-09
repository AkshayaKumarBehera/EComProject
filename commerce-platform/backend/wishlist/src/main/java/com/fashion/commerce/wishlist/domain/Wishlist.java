package com.fashion.commerce.wishlist.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.util.*;

/**
 * A customer's saved products.
 *
 * <p>Modelled as a named list rather than a flat set of flags because "Wedding"
 * and "Everyday" are how people actually use one, and a second list later is
 * then data rather than a migration. One default list is created on first use.
 */
@Entity
@Table(name = "wishlist")
public class Wishlist extends BaseEntity {

    @Column(name = "customer_id", nullable = false) private UUID customerId;
    @Column(name = "name", nullable = false, length = 120) private String name = "My Wishlist";
    @Column(name = "is_default", nullable = false) private boolean defaultList = true;

    @OneToMany(mappedBy = "wishlist", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("addedAt DESC")
    private List<WishlistEntry> entries = new ArrayList<>();

    protected Wishlist() {}

    public Wishlist(UUID customerId) { this.customerId = customerId; }

    /** A second, named list — never the default; a customer already has one of those. */
    public Wishlist(UUID customerId, String name) {
        this.customerId = customerId;
        this.name = name;
        this.defaultList = false;
    }

    public UUID getCustomerId() { return customerId; }
    public String getName() { return name; }
    public boolean isDefaultList() { return defaultList; }
    public List<WishlistEntry> getEntries() { return Collections.unmodifiableList(entries); }

    public void rename(String name) { this.name = name; }

    /**
     * Promotes this list to default. Only called when the previous default was
     * just deleted — a customer's lists are created with at most one default to
     * begin with, so this never needs to demote another.
     */
    void makeDefault() { this.defaultList = true; }

    public Optional<WishlistEntry> entryFor(UUID productId, UUID variantId) {
        return entries.stream()
            .filter(e -> e.getProductId().equals(productId)
                      && Objects.equals(e.getVariantId(), variantId))
            .findFirst();
    }

    /** Adding something already saved is a no-op, not an error — the customer's intent is met. */
    WishlistEntry add(UUID productId, UUID variantId) {
        return entryFor(productId, variantId).orElseGet(() -> {
            WishlistEntry entry = new WishlistEntry(this, productId, variantId);
            entries.add(entry);
            return entry;
        });
    }

    void remove(WishlistEntry entry) { entries.remove(entry); }
}
