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
}
