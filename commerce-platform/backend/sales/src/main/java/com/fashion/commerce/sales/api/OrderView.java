package com.fashion.commerce.sales.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * {@code guestLookupToken} is populated only in the response to placement, and
 * only for a guest. It is the sole means of retrieving that order later, so it
 * is returned once and never echoed back on subsequent reads.
 */
public record OrderView(UUID id, String orderNumber, String status,
                        BigDecimal subtotal, BigDecimal discountTotal, BigDecimal taxTotal,
                        BigDecimal deliveryCost, BigDecimal codSurcharge, BigDecimal grandTotal,
                        String currency,
                        String paymentMethod, Instant placedAt, ShippingAddress shipping,
                        String fulfilmentType, UUID pickupWarehouseId,
                        String guestLookupToken,
                        List<OrderLineView> lines,
                        List<ConsignmentView> consignments,
                        /** Null unless the order was placed with a billing address (express checkout). */
                        BillingAddress billing) {

    /** One parcel's delivery address, as it was at placement — not the customer's current one. */
    public record ShippingAddress(String recipientName, String phone, String line1, String line2,
                                  String city, String state, String postalCode) {}

    /** One line item: what was bought, at what it cost, with what came off it. */
    public record OrderLineView(String sku, String productName, String imageUrl, int quantity,
                                BigDecimal unitPrice, BigDecimal discountAmount,
                                BigDecimal taxAmount, BigDecimal lineTotal) {}

    /**
     * One parcel. Each carries its own invoice because each may leave from a
     * different state under a different GST registration.
     */
    public record ConsignmentView(UUID id, String code, UUID warehouseId,
                                  String originStateCode, String placeOfSupplyState,
                                  String taxTreatment, String invoiceNumber, String status,
                                  String carrier, String trackingId, Instant shippedAt, Instant deliveredAt) {}
}
