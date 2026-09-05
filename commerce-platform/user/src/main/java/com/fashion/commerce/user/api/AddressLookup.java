package com.fashion.commerce.user.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Addresses that are not address-book entries.
 *
 * <p>{@link AccountService} is scoped to one customer by construction, which is
 * what makes it safe; this is the deliberate exception, and it is a separate
 * interface so that the exception stays visible at every call site rather than
 * hiding among the customer-scoped methods.
 *
 * <p>It exists for guest checkout: a parcel needs a destination before there is
 * anybody to own one. Neither method performs an authorisation check — callers
 * must have established that the address belongs to the cart or customer they
 * are acting for <em>before</em> calling.
 */
public interface AddressLookup {

    /**
     * Reads any address by id, owned or not.
     *
     * <p>Unscoped, so a caller must already know it is entitled to this id. The
     * cart endpoints call it only for the id stored on a cart they have already
     * authorised.
     */
    Optional<AddressView> byId(UUID addressId);

    /**
     * An address with no owner, for a cart with no customer.
     *
     * <p>Detached rows never appear in anybody's saved addresses — the address
     * book filters on {@code customer_id} — and are removed when the cart that
     * referenced them lets them go.
     */
    AddressView createDetached(AddressCommand command);

    /** Replaces a detached address in place; a no-op if it has an owner. */
    Optional<AddressView> updateDetached(UUID addressId, AddressCommand command);

    /** Deletes an address only if it is detached. An owned one is left alone. */
    void deleteIfDetached(UUID addressId);
}
