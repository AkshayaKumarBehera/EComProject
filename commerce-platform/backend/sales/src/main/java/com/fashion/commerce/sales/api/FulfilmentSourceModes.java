package com.fashion.commerce.sales.api;

/**
 * The three ways a parcel can be dispatched, as the {@code
 * warehouse.fulfilment_mode} column stores them.
 *
 * <p>Restated here rather than imported from {@code inventory} so a
 * dispatcher — which is an adapter to somebody else's API — never has to
 * depend on the warehouse module to know which mode it serves. The values are
 * a database contract shared by both sides, not one module's private enum;
 * V27's own CHECK constraint is the authority.
 */
public final class FulfilmentSourceModes {

    /** Owned distribution centre, retail store or dark store — dispatched in-house. */
    public static final String OWNED_DC = "OWNED_DC";

    /** A third-party logistics operator running the site on our behalf. */
    public static final String THIRD_PARTY_3PL = "THIRD_PARTY_3PL";

    /** A vendor holding its own stock and shipping direct to the customer. */
    public static final String DROP_SHIP_VENDOR = "DROP_SHIP_VENDOR";

    private FulfilmentSourceModes() {}
}
