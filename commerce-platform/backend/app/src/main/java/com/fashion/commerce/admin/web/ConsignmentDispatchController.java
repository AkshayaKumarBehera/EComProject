package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.OrderOperationsService;
import com.fashion.commerce.sales.api.ConsignmentDispatchService.DispatchView;
import org.springframework.web.bind.annotation.*;

/**
 * Dispatches one parcel to whichever fulfilment source its warehouse belongs
 * to — an owned DC, a 3PL operator, or a drop-ship vendor.
 *
 * <p>Nested under the order because that is how an operator finds a parcel,
 * and because dispatching is an order-fulfilment action rather than a
 * warehouse one. Which of the three sources handles it is never a parameter:
 * it is resolved from the warehouse, so an operator cannot accidentally send
 * an owned-DC parcel to a 3PL.
 *
 * <p>{@code carrier}/{@code trackingId} are the operator's own courier
 * booking and are only used by an owned DC, where staff book it themselves.
 * A 3PL or vendor returns its own and ignores whatever is passed here.
 */
@RestController
@RequestMapping("/admin/v1/orders/{orderNumber}/consignments")
class ConsignmentDispatchController {

    private final OrderOperationsService operations;

    ConsignmentDispatchController(OrderOperationsService operations) {
        this.operations = operations;
    }

    record DispatchRequestBody(String carrier, String trackingId) {}

    @PostMapping("/{consignmentCode}/dispatch")
    DispatchView dispatch(@PathVariable String orderNumber, @PathVariable String consignmentCode,
                          @RequestBody(required = false) DispatchRequestBody request) {
        return operations.dispatchConsignment(orderNumber, consignmentCode,
            request == null ? null : request.carrier(),
            request == null ? null : request.trackingId());
    }

    /**
     * Pick and pack without releasing — only a 3PL supports it; the other two
     * sources answer 422 rather than pretending to stage something.
     */
    @PostMapping("/{consignmentCode}/prepare")
    DispatchView prepare(@PathVariable String orderNumber, @PathVariable String consignmentCode) {
        return operations.prepareConsignment(orderNumber, consignmentCode);
    }

    record SourceRequestBody(String warehouseCode) {}

    /** Points a back order at a warehouse so it can be dispatched. */
    @PutMapping("/{consignmentCode}/source")
    DispatchView source(@PathVariable String orderNumber, @PathVariable String consignmentCode,
                        @RequestBody SourceRequestBody request) {
        return operations.sourceConsignment(orderNumber, consignmentCode, request.warehouseCode());
    }
}
