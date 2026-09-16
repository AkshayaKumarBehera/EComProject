package com.fashion.commerce.inventory.api;

import java.util.UUID;

/**
 * Where a parcel is dispatched from, and by whom.
 *
 * <p>Distinct from {@link WarehouseRef}, which answers "which building" —
 * this answers "who physically moves the goods, over what interface". The two
 * are genuinely independent: an owned distribution centre and a 3PL-operated
 * one are both {@code DISTRIBUTION_CENTER}, and only the second needs an API
 * call before anything ships.
 *
 * <p>{@code partner} is null exactly when {@code fulfilmentMode} is
 * {@code OWNED_DC} — an owned site has no counterparty to call, which is what
 * makes it owned. The database enforces that pairing (see V27's
 * {@code warehouse_partner_matches_mode}), so a caller may rely on it rather
 * than re-checking.
 */
public record FulfilmentSource(UUID warehouseId, String warehouseCode, String warehouseName,
                               String fulfilmentMode, PartnerRef partner) {

    /** Owned distribution centre or retail/dark store — dispatched in-house. */
    public static final String OWNED_DC = "OWNED_DC";

    /** A third-party logistics operator running the site on our behalf. */
    public static final String THIRD_PARTY_3PL = "THIRD_PARTY_3PL";

    /** A vendor that holds its own stock and ships direct to the customer. */
    public static final String DROP_SHIP_VENDOR = "DROP_SHIP_VENDOR";

    /**
     * The external party and how to reach it.
     *
     * <p>{@code credentialsRef} is a reference into the secret manager, never
     * the secret — the same rule {@code merchant_account.webhook_secret_ref}
     * already follows.
     */
    public record PartnerRef(UUID id, String code, String name, String mode,
                             String endpointUrl, String credentialsRef, int leadTimeDays) {}

    public boolean isOwnedDc() { return OWNED_DC.equals(fulfilmentMode); }
}
