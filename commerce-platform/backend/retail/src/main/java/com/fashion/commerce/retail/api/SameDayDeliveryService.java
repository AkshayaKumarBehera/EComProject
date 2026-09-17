package com.fashion.commerce.retail.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Eligibility boundary for delivery from a nearby retail inventory location.
 *
 * <p>It is intentionally separate from total online availability: same-day
 * delivery is a promise only when one local store can fulfil every requested
 * SKU within its delivery radius, before its cut-off, with courier capacity.
 */
public interface SameDayDeliveryService {

    Eligibility check(Request request);

    record Request(UUID storeId, List<Line> lines, double latitude, double longitude,
                   Instant requestedAt) {}

    record Line(UUID variantId, int quantity) {}

    record Eligibility(boolean available, UUID fulfilmentLocationId,
                       String fulfilmentLocationCode, Instant orderBy,
                       Instant estimatedDeliveryAt, String unavailableReason) {}
}
