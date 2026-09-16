package com.fashion.commerce.fulfilment.web;

import com.fashion.commerce.sales.api.ConsignmentTrackingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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

    record ShortfallLine(@NotBlank String sku, int shortfall) {}

    record PartialCallback(@NotBlank String consignmentCode, String carrier, String trackingId,
                           List<ShortfallLine> shortfalls) {}

    record CancelledCallback(@NotBlank String consignmentCode, String reason) {}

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

    /**
     * Part of the parcel went; the rest is on back order — SAP's
     * {@code PARTIAL}. The short units move to a new consignment rather than
     * being dropped: the customer paid for them and is still owed them.
     */
    @PostMapping("/partial")
    Map<String, String> partial(@Valid @RequestBody PartialCallback callback) {
        List<ConsignmentTrackingService.Shortfall> shortfalls =
            callback.shortfalls() == null ? List.of()
                : callback.shortfalls().stream()
                    .map(line -> new ConsignmentTrackingService.Shortfall(line.sku(), line.shortfall()))
                    .toList();
        tracking.partiallyFulfilled(callback.consignmentCode(), shortfalls,
            callback.carrier(), callback.trackingId());
        return Map.of("result", "APPLIED");
    }

    /** None of it went and none of it will — SAP's {@code CANCEL}. */
    @PostMapping("/cancelled")
    Map<String, String> cancelled(@Valid @RequestBody CancelledCallback callback) {
        tracking.cancelled(callback.consignmentCode(), callback.reason());
        return Map.of("result", "APPLIED");
    }
}
