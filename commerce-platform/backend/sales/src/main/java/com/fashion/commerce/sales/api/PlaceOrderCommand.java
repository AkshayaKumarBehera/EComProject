package com.fashion.commerce.sales.api;

import java.util.UUID;

/**
 * Everything checkout must supply to turn a cart into an order.
 *
 * <p>{@code shipStateCode} is the GST state code of the delivery address, not
 * its printed name: it is one half of the intra-versus-inter-state determination
 * and cannot be reliably recovered from free text later.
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
    UUID pickupWarehouseId
) {
    /** Backwards-compatible delivery checkout command. */
    public PlaceOrderCommand(UUID cartId, String recipientName, String phone, String line1,
                             String line2, String city, String shipStateCode, String postalCode,
                             String guestEmail, UUID customerId) {
        this(cartId, recipientName, phone, line1, line2, city, shipStateCode, postalCode,
            guestEmail, customerId, "DELIVERY", null);
    }

    public PlaceOrderCommand {
        if (cartId == null)        throw new IllegalArgumentException("cartId is required");
        if (shipStateCode == null) throw new IllegalArgumentException("shipStateCode is required");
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
