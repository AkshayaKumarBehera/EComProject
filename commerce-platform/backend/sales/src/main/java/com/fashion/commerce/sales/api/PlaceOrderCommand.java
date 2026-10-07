package com.fashion.commerce.sales.api;

import java.util.UUID;

/**
 * Everything checkout must supply to turn a cart into an order.
 *
 * <p>{@code shipStateCode} is the GST state code of the delivery address, not
 * its printed name: it is one half of the intra-versus-inter-state determination
 * and cannot be reliably recovered from free text later. It exists only for
 * Indian addresses; elsewhere {@code shipRegion} carries the printed state or
 * province.
 *
 * <p>{@code shipCountry} is ISO 3166-1 alpha-2 and defaults to {@code IN} for
 * clients that predate it. It must match the cart's country — the cart was
 * priced, taxed and quoted shipping for that country, not for wherever the
 * address happens to be.
 */
public record PlaceOrderCommand(
    UUID cartId,
    String recipientName,
    String phone,
    String line1,
    String line2,
    String city,
    String shipStateCode,
    String postalCode,
    String guestEmail,
    UUID customerId,
    String fulfilmentType,
    UUID pickupWarehouseId,
    String shipCountry,
    String shipRegion,
    /** Null for ordinary checkout; express checkout supplies the default billing address. */
    BillingAddress billingAddress
) {
    /** Without a billing address, as every caller built the command before it existed. */
    public PlaceOrderCommand(UUID cartId, String recipientName, String phone, String line1,
                             String line2, String city, String shipStateCode, String postalCode,
                             String guestEmail, UUID customerId, String fulfilmentType,
                             UUID pickupWarehouseId, String shipCountry, String shipRegion) {
        this(cartId, recipientName, phone, line1, line2, city, shipStateCode, postalCode,
            guestEmail, customerId, fulfilmentType, pickupWarehouseId, shipCountry, shipRegion, null);
    }

    /** Indian-address checkout command, as every client sent before shipCountry existed. */
    public PlaceOrderCommand(UUID cartId, String recipientName, String phone, String line1,
                             String line2, String city, String shipStateCode, String postalCode,
                             String guestEmail, UUID customerId, String fulfilmentType,
                             UUID pickupWarehouseId) {
        this(cartId, recipientName, phone, line1, line2, city, shipStateCode, postalCode,
            guestEmail, customerId, fulfilmentType, pickupWarehouseId, "IN", null, null);
    }

    /** Backwards-compatible delivery checkout command. */
    public PlaceOrderCommand(UUID cartId, String recipientName, String phone, String line1,
                             String line2, String city, String shipStateCode, String postalCode,
                             String guestEmail, UUID customerId) {
        this(cartId, recipientName, phone, line1, line2, city, shipStateCode, postalCode,
            guestEmail, customerId, "DELIVERY", null, "IN", null, null);
    }

    public PlaceOrderCommand {
        if (cartId == null)        throw new IllegalArgumentException("cartId is required");
        if (shipCountry == null || shipCountry.isBlank()) shipCountry = "IN";
        shipCountry = shipCountry.trim().toUpperCase(java.util.Locale.ROOT);
        // Address formats, including the Indian state code, are checked at
        // placement: they depend on the country, and the failure is a 400 there.
        if (customerId == null && (guestEmail == null || guestEmail.isBlank())) {
            throw new IllegalArgumentException("an order needs either a customer or a guest email");
        }
        if (fulfilmentType == null) fulfilmentType = "DELIVERY";
        if (!"DELIVERY".equals(fulfilmentType) && !"PICKUP".equals(fulfilmentType)) {
            throw new IllegalArgumentException("fulfilmentType must be DELIVERY or PICKUP");
        }
        if ("PICKUP".equals(fulfilmentType) && pickupWarehouseId == null) {
            throw new IllegalArgumentException("pickupWarehouseId is required for PICKUP");
        }
    }
}
