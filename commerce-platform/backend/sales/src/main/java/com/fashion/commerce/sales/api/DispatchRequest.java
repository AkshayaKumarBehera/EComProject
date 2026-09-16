package com.fashion.commerce.sales.api;

import java.util.List;
import java.util.UUID;

/**
 * Everything a dispatcher needs to get one parcel moving.
 *
 * <p>Self-contained by design: the partner's endpoint and credential
 * reference are carried here rather than looked up by the dispatcher, so a
 * dispatcher never reads the warehouse table and a test can drive one without
 * a database at all — the same shape {@code GatewayRequest} already has.
 *
 * <p>{@code idempotencyKey} carries the same contract as the payment port:
 * repeating a dispatch with the same key must return the original outcome
 * rather than booking a second parcel. A retried admin click, or a retried
 * outbox delivery, must not put two shipments on the road.
 *
 * <p>{@code carrier}/{@code trackingId} are the operator's own booking, and
 * are only meaningful for an owned DC — where staff book the courier
 * themselves. A 3PL or a vendor returns its own, so both are null there.
 */
public record DispatchRequest(UUID consignmentId, String consignmentCode, String orderNumber,
                              UUID warehouseId, String warehouseCode,
                              PartnerEndpoint partner, ShipTo shipTo, List<Line> lines,
                              String carrier, String trackingId, String idempotencyKey) {

    /** Null for an owned DC — see {@code FulfilmentSource}'s own note on why. */
    public record PartnerEndpoint(String code, String endpointUrl, String credentialsRef) {}

    public record ShipTo(String recipientName, String phone, String line1, String line2,
                         String city, String stateCode, String postalCode, String country) {}

    public record Line(String sku, String productName, int quantity) {}

    public DispatchRequest {
        if (lines == null) lines = List.of();
    }
}
