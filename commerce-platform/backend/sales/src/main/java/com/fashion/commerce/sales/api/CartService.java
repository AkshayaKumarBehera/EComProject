package com.fashion.commerce.sales.api;

import java.util.UUID;

/**
 * All mutations recalculate before returning, so a caller can never observe a
 * cart whose totals disagree with its lines.
 */
public interface CartService {

    /** An unowned cart. Retained for fixtures and internal callers. */
    CartView create(UUID storeId, String currency, String locale);

    /**
     * Creates a cart that records the market it was built in.
     *
     * <p>Without this the market is only ever set by a later market change, so a
     * fresh cart prices store-wide — which for a catalogue priced per market
     * means no price at all.
     */
    CartView create(UUID storeId, String currency, String locale, CartContext context);

    /**
     * A cart belonging to a signed-in customer.
     *
     * <p>Ownership is set at creation rather than inferred later: a cart with no
     * owner can be claimed by whoever learns its id, and by the time checkout
     * needs to know whose cart it is, there is nothing left to decide it from.
     */
    CartView createFor(UUID storeId, String currency, String locale, UUID customerId);

    CartView createFor(UUID storeId, String currency, String locale, UUID customerId,
                       CartContext context);

    /**
     * A guest cart, reachable only by the returned token.
     *
     * <p>There is no session and no account, so the token is the whole
     * credential — {@link CartView#guestToken()} carries it back exactly once.
     */
    CartView createGuest(UUID storeId, String currency, String locale);

    CartView createGuest(UUID storeId, String currency, String locale, CartContext context);

    /** Sets where the cart ships to. The address is not re-validated here. */
    CartView setDeliveryAddress(UUID cartId, UUID addressId);

    /** Removes the delivery address, leaving the cart otherwise untouched. */
    CartView clearDeliveryAddress(UUID cartId);

    /** Adding a variant already present increases its quantity rather than duplicating the line. */
    CartView addEntry(UUID cartId, UUID variantId, int quantity);

    /** Quantity zero removes the line. */
    CartView updateQuantity(UUID cartId, UUID variantId, int quantity);

    CartView removeEntry(UUID cartId, UUID variantId);

    /** Choosing a mode re-prices delivery immediately; the ladder depends on the subtotal. */
    CartView setDeliveryMode(UUID cartId, String deliveryModeCode);

    /** PREPAID or COD. COD may add a surcharge, and may be refused by store policy. */
    CartView setPaymentMethod(UUID cartId, String paymentMethod);

    CartView get(UUID cartId);

    /** Re-prices the cart without changing it — used after a voucher moves. */
    CartView touch(UUID cartId);

    /** The contact address for a guest order. Null clears it. */
    CartView setEmail(UUID cartId, String email);

    /**
     * Turns an anonymous cart into a customer's own.
     *
     * <p>What OCC calls restoring a cart at login. The guest token is dropped in
     * the same step: it was the credential for an unowned cart, and leaving it
     * live would let whoever still holds it keep reaching a cart that now
     * belongs to somebody.
     */
    CartView claim(UUID cartId, UUID customerId);

    /**
     * Folds one cart's lines into another and abandons the source.
     *
     * <p>Quantities add rather than overwrite: a shopper who put two of
     * something in before signing in and one after wants three, not one.
     */
    CartView merge(UUID sourceCartId, UUID targetCartId);

    /**
     * Sets a cart aside under a name, so it stops being the session cart.
     *
     * <p>The name must be unique among that customer's saved carts: a list whose
     * whole purpose is for a person to recognise which basket is which is
     * useless with two entries called "Diwali shopping".
     */
    CartView save(UUID cartId, String name, String description);

    /** Brings a saved cart back as the active one. */
    CartView restore(UUID cartId);

    /** Removes the save attributes, leaving an ordinary cart for the sweeper. */
    CartView flagForDeletion(UUID cartId);

    /**
     * Copies a saved cart into a second saved cart.
     *
     * <p>A copy, not a reference — the point is to reuse a basket without
     * consuming it, so editing the clone must not disturb the original.
     */
    CartView cloneSaved(UUID cartId, String name, String description);

    /** A customer's saved carts, most recently saved first. */
    java.util.List<CartView> savedCarts(UUID customerId, UUID storeId, int page, int size);

    /** Marks the cart abandoned. Carts are never physically deleted — an
     *  abandoned basket is the most useful record in the table. */
    void discard(UUID cartId);

    /**
     * Re-checks every line against current stock and price.
     *
     * <p>A cart can sit for days. This is the moment before payment when a line
     * that has since sold out has to be reported rather than sold again.
     */
    java.util.List<CartIssue> validate(UUID cartId);

    /**
     * One thing that changed, in OCC's vocabulary.
     *
     * <p>{@code statusCode} mirrors SAP's CommerceCartModificationStatus so a
     * stock storefront can branch on it: {@code success},
     * {@code noStock}, {@code lowStock}, {@code unavailable}.
     */
    record CartIssue(String statusCode, UUID variantId, String sku,
                     int requestedQuantity, int allowedQuantity, String message) {}
}
