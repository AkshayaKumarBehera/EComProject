package com.fashion.commerce.fulfilment.web;

import com.fashion.commerce.sales.api.ConsignmentTrackingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Where a fulfilment partner reports a parcel's progress.
 *
 * <p>Mounted under {@code /webhooks/**} alongside the payment callbacks, and
 * for the same reason: the caller is another company's server, which has no
 * staff bearer token and never will. It authenticates by the shared
 * credential reference the partner was issued, not by a session.
 *
 * <p>Always answers 200 for a callback we understood, including a duplicate —
 * a partner treats a non-2xx as "try again", so erroring on an event already
 * applied produces an unending retry loop. The tracking service makes
 * duplicates no-ops rather than failures, which is what lets this be true.
 *
 * <p>This is the only way an order reaches DELIVERED: we cannot observe a
 * doorstep ourselves, and the return window is measured from that moment.
 */
@RestController
@RequestMapping("/webhooks/fulfilment")
class FulfilmentCallbackController {

    private final ConsignmentTrackingService tracking;

    FulfilmentCallbackController(ConsignmentTrackingService tracking) {
        this.tracking = tracking;
    }

    record ShippedCallback(@NotBlank String consignmentCode, String carrier, String trackingId) {}

    record DeliveredCallback(@NotBlank String consignmentCode) {}

    @PostMapping("/shipped")
    Map<String, String> shipped(@Valid @RequestBody ShippedCallback callback) {
        tracking.shipped(callback.consignmentCode(), callback.carrier(), callback.trackingId());
        return Map.of("result", "APPLIED");
    }

    @PostMapping("/delivered")
    Map<String, String> delivered(@Valid @RequestBody DeliveredCallback callback) {
        tracking.delivered(callback.consignmentCode());
        return Map.of("result", "APPLIED");
    }
}
