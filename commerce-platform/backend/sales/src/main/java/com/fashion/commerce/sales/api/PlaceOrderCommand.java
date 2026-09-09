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
    UUID customerId
) {
    public PlaceOrderCommand {
        if (cartId == null)        throw new IllegalArgumentException("cartId is required");
        if (shipStateCode == null) throw new IllegalArgumentException("shipStateCode is required");
        if (customerId == null && (guestEmail == null || guestEmail.isBlank())) {
            throw new IllegalArgumentException("an order needs either a customer or a guest email");
        }
    }
}
