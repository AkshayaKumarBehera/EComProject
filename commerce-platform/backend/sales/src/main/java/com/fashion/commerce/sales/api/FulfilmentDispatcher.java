package com.fashion.commerce.sales.api;

/**
 * The fulfilment-source port — one implementation per way of getting a parcel
 * onto the road.
 *
 * <p>Three exist: an owned distribution centre (no external call at all), a
 * 3PL operator running a site on our behalf, and a vendor shipping direct to
 * the customer from its own stock. They differ in who to tell and what comes
 * back, not in what the order layer wants — which is exactly why this is a
 * port rather than three branches inside the dispatch service.
 *
 * <p>This interface deliberately exists before any real partner integration
 * does, for the same reason {@link com.fashion.commerce.sales.api.DispatchRequest}
 * carries its own idempotency key: contracting a 3PL or onboarding a vendor
 * has a lead time measured in weeks, and a direct integration written first
 * would have to be unpicked from dispatch, tracking and returns to add the
 * second one.
 *
 * <p>Every implementation must honour {@link DispatchRequest#idempotencyKey()}:
 * repeating a call with the same key returns the original outcome rather than
 * booking a second parcel.
 */
public interface FulfilmentDispatcher {

    /**
     * The {@code warehouse.fulfilment_mode} value this dispatcher handles —
     * {@code OWNED_DC}, {@code THIRD_PARTY_3PL} or {@code DROP_SHIP_VENDOR}.
     */
    String mode();

    DispatchResult dispatch(DispatchRequest request);

    /**
     * Whether this source can pick and pack on one instruction and release on
     * a later one — SAP Commerce splits these as {@code prepareConsignment}
     * and {@code shipConsignment}.
     *
     * <p>A capability rather than a required method, because for two of the
     * three sources the split is not real. An owned DC's staff pick and book a
     * courier as one act; a vendor is sent a purchase order against stock we
     * do not own and decides its own schedule. Forcing all three to implement
     * it would produce exactly the empty no-op SAP's own mock carries for
     * {@code shipConsignment} — a method that exists to satisfy an interface
     * rather than to do anything.
     *
     * <p>It is real for a 3PL: stock we already own, staff who can stage a
     * parcel on the dock and hold it until we say go — which is what lets a
     * fraud check clear or a cut-off batch before anything leaves.
     */
    default boolean supportsTwoPhaseDispatch() { return false; }

    /**
     * Picks and packs without releasing. The parcel is staged at the source
     * and goes nowhere until {@link #dispatch} follows.
     *
     * @throws UnsupportedOperationException if {@link #supportsTwoPhaseDispatch}
     *         is false — the caller is expected to ask first
     */
    default DispatchResult prepare(DispatchRequest request) {
        throw new UnsupportedOperationException(
            mode() + " dispatches in a single step; there is nothing to prepare separately");
    }
}
