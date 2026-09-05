package com.fashion.commerce.wishlist.api;

import java.util.List;
import java.util.UUID;

public interface WishlistService {

    /** Every named list this customer has, as cards — nothing to render each one's items yet. */
    List<WishlistSummary> listsFor(UUID customerId);

    /** One list's full contents. */
    WishlistView get(UUID customerId, UUID wishlistId);

    /** The default list, created on first use — what a product page's save button targets. */
    WishlistView getDefault(UUID customerId);

    WishlistSummary createList(UUID customerId, String name);

    WishlistSummary renameList(UUID customerId, UUID wishlistId, String name);

    /**
     * Refused when this is the customer's only list — there must always be
     * somewhere for a product page's save button to land. Deleting the default
     * list promotes the next-oldest one.
     */
    void deleteList(UUID customerId, UUID wishlistId);

    /**
     * @param wishlistId which list to save into; null saves to the default —
     *        what a product page's save button, which knows nothing about
     *        named lists, relies on
     * @param variantId optional — a customer may save a style before choosing a size
     */
    WishlistView add(UUID customerId, UUID wishlistId, String productCode, UUID variantId);

    WishlistView remove(UUID customerId, UUID entryId);

    /** Reassigns a saved item to a different list — how something saved from a product page ends up organized. */
    WishlistView moveEntry(UUID customerId, UUID entryId, UUID targetWishlistId);

    /**
     * Moves a saved item into the cart and off the list.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if no variant has
     *         been chosen — a size must be picked before anything can be bought
     */
    WishlistView moveToCart(UUID customerId, UUID entryId, UUID cartId);

    /** {@code coverImageUrl} is the most recently added item's photo — null for an empty list. */
    record WishlistSummary(UUID id, String name, boolean defaultList, int itemCount, String coverImageUrl) {}
}
