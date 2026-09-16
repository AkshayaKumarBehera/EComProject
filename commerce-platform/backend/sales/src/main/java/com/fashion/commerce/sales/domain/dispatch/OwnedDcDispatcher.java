package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.DispatchRequest;
import com.fashion.commerce.sales.api.DispatchResult;
import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import com.fashion.commerce.sales.api.FulfilmentSourceModes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * An owned distribution centre, retail store or dark store — dispatched by our
 * own staff.
 *
 * <p>There is no external call here, and that is the whole point of the mode
 * rather than an omission: the warehouse team picks, packs and books the
 * courier themselves, so the carrier and tracking number arrive from the
 * operator on the dispatch request instead of from anyone's API.
 *
 * <p>A booking reference is still generated, so every parcel has one
 * identifier shape regardless of who shipped it — an owned dispatch that
 * returned nothing would make "find the parcel by reference" a query that
 * works for two of the three modes.
 */
class OwnedDcDispatcher implements FulfilmentDispatcher {

    private final Map<String, DispatchResult> byIdempotencyKey = new ConcurrentHashMap<>();

    @Override
    public String mode() { return FulfilmentSourceModes.OWNED_DC; }

    @Override
    public DispatchResult dispatch(DispatchRequest request) {
        return byIdempotencyKey.computeIfAbsent(request.idempotencyKey(), key -> {
            // The courier booking is the operator's to make; without it there is
            // nothing to track and the parcel is not really dispatched yet.
            if (isBlank(request.carrier())) {
                return DispatchResult.rejected("carrier_required",
                    "Enter the carrier this parcel was booked with before dispatching from an owned site");
            }
            return DispatchResult.accepted("PL-" + request.consignmentCode(),
                request.carrier(), request.trackingId());
        });
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
