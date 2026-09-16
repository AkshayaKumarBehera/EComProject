package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.ConsignmentTrackingService;
import com.fashion.commerce.sales.api.FulfilmentProcessService;
import com.fashion.commerce.sales.api.FulfilmentSignal;
import com.fashion.commerce.sales.api.FulfilmentState;
import com.fashion.commerce.sales.persistence.ConsignmentRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultConsignmentTrackingService implements ConsignmentTrackingService {

    /** Past these, the parcel is physically moving and a warehouse cannot recall it. */
    private static final Set<String> GONE = Set.of("SHIPPED", "IN_TRANSIT", "DELIVERED", "PICKED_UP");

    /** Order states past which parking is meaningless — it has already gone. */
    private static final Set<FulfilmentState> PAST_DISPATCH = Set.of(
        FulfilmentState.SHIPPED, FulfilmentState.DELIVERED, FulfilmentState.COMPLETED);

    private final ConsignmentRepository consignments;
    private final FulfilmentProcessService processes;

    DefaultConsignmentTrackingService(ConsignmentRepository consignments,
                                      FulfilmentProcessService processes) {
        this.consignments = consignments;
        this.processes = processes;
    }

    @Override
    @Transactional
    public void shipped(String consignmentCode, String carrier, String trackingId) {
        Consignment consignment = requireDispatched(consignmentCode);
        consignment.track(carrier, trackingId);
        consignment.stamp("SHIPPED", Instant.now());
        advanceOrderIfFullyShipped(consignment, "shipped");
    }

    @Override
    @Transactional
    public void partiallyFulfilled(String consignmentCode, List<Shortfall> shortfalls,
                                   String carrier, String trackingId) {
        Consignment consignment = requireDispatched(consignmentCode);
        if (shortfalls == null || shortfalls.isEmpty()) {
            // Nothing short is not a partial: treat it as the complete report it
            // actually is, rather than creating an empty back order.
            shipped(consignmentCode, carrier, trackingId);
            return;
        }

        CustomerOrder order = consignment.getOrder();
        Consignment backOrder = order.addConsignment(
            backOrderCode(order), null);   // unsourced: it needs re-sourcing before it can move

        for (Shortfall shortfall : shortfalls) {
            ConsignmentEntry line = consignment.getEntries().stream()
                .filter(e -> e.getOrderEntry().getSku().equals(shortfall.sku()))
                .findFirst()
                .orElseThrow(() -> BusinessException.unprocessable("fulfilment.unknown_shortfall_line",
                    "Consignment " + consignmentCode + " does not carry SKU " + shortfall.sku()));

            if (shortfall.shortfall() < 1 || shortfall.shortfall() > line.getQuantity()) {
                throw BusinessException.unprocessable("fulfilment.shortfall_out_of_range",
                    "Shortfall of %d is not valid for a line carrying %d units of %s"
                        .formatted(shortfall.shortfall(), line.getQuantity(), shortfall.sku()));
            }

            backOrder.addEntry(line.getOrderEntry(), shortfall.shortfall());

            int remaining = line.getQuantity() - shortfall.shortfall();
            if (remaining == 0) {
                // The whole line was short — it belongs entirely to the back
                // order now, and leaving a zero-quantity line on the shipped
                // parcel would put a phantom row on its invoice.
                consignment.removeEntry(line);
            } else {
                line.reduceTo(remaining);
            }
        }

        if (consignment.getEntries().isEmpty()) {
            // Everything was short. That is a cancellation of this parcel, not a
            // shipment of nothing — the back order now carries the whole order.
            consignment.decline("Warehouse could fill none of this consignment");
        } else {
            consignment.track(carrier, trackingId);
            consignment.stamp("SHIPPED", Instant.now());
        }

        // Deliberately not advanced to SHIPPED: part of this order is still
        // owed, and telling the customer it has shipped would be false — and
        // would capture payment (PaymentCaptureOnDispatch) for goods nobody has
        // sourced yet. It resumes when the back order is dispatched and ships.
        //
        // A late report — the order already shipped before the warehouse
        // admitted the shortfall — still creates the back order, because the
        // customer is owed those units either way. It just does not park: the
        // order genuinely did ship, and there is no reverse transition to walk
        // it back to.
        parkUnlessAlreadyGone(order.getId());
    }

    @Override
    @Transactional
    public void cancelled(String consignmentCode, String reason) {
        Consignment consignment = requireDispatched(consignmentCode);
        if (GONE.contains(consignment.getStatus())) {
            throw BusinessException.conflict("fulfilment.already_shipped",
                "Consignment " + consignmentCode + " has already shipped — this is a return, not a cancellation");
        }
        consignment.decline(reason == null ? "Cancelled by the fulfilment partner" : reason);

        // The order is only cancelled when nothing is left to send. A
        // multi-parcel order losing one warehouse still has the others.
        boolean nothingLeft = consignment.getOrder().getConsignments().stream()
            .allMatch(c -> "CANCELLED".equals(c.getStatus()));
        UUID orderId = consignment.getOrder().getId();
        UUID processId = processes.startFor(orderId);

        if (nothingLeft) {
            FulfilmentState current = processes.currentState(orderId).orElseThrow();
            if (current.on("CANCELLED").isPresent()) {
                processes.signal(processId, new FulfilmentSignal("CANCELLED",
                    "track:" + consignmentCode + ":cancelled", Map.of()));
            }
        } else {
            processes.park(processId);
        }
    }

    @Override
    @Transactional
    public void delivered(String consignmentCode) {
        Consignment consignment = requireDispatched(consignmentCode);
        consignment.stamp("DELIVERED", Instant.now());
        advance(consignment.getOrder().getId(), List.of("DELIVERED"),
            "track:" + consignmentCode + ":delivered");
    }

    // ------------------------------------------------------------- helpers

    private Consignment requireDispatched(String consignmentCode) {
        Consignment consignment = consignments.findByCode(consignmentCode)
            .orElseThrow(() -> BusinessException.notFound("Consignment", consignmentCode));
        if (!consignment.isDispatched()) {
            // A partner reporting progress on something we never handed them is
            // a genuine integration fault, not a race — surfacing it as 422
            // rather than silently accepting keeps a misrouted callback visible.
            throw BusinessException.unprocessable("fulfilment.not_dispatched",
                "Consignment " + consignmentCode + " has not been dispatched");
        }
        return consignment;
    }

    /**
     * The order ships when every parcel has. A multi-parcel order — which a
     * partial fulfilment creates — must not be reported shipped on the
     * strength of its first parcel.
     */
    private void advanceOrderIfFullyShipped(Consignment consignment, String reason) {
        UUID orderId = consignment.getOrder().getId();
        boolean allGone = consignment.getOrder().getConsignments().stream()
            .filter(c -> !"CANCELLED".equals(c.getStatus()))
            .allMatch(c -> GONE.contains(c.getStatus()));

        if (allGone) {
            advance(orderId, List.of("ALLOCATED", "PICKED", "SHIPPED"),
                "track:" + consignment.getCode() + ":" + reason);
        } else {
            parkUnlessAlreadyGone(orderId);
        }
    }

    /**
     * Parks only while the order is still ours to move. Past SHIPPED there is
     * nothing to wait for that would change its state, and marking a delivered
     * order WAITING would put it back on an operator queue it has no business
     * being on.
     */
    private void parkUnlessAlreadyGone(UUID orderId) {
        FulfilmentState current = processes.currentState(orderId).orElseThrow();
        if (!PAST_DISPATCH.contains(current)) {
            processes.park(processes.startFor(orderId));
        }
    }

    private String backOrderCode(CustomerOrder order) {
        return "CN-" + order.getOrderNumber() + "-" + (order.getConsignments().size() + 1);
    }

    /**
     * Only signals what the current state actually accepts, so a duplicate
     * callback — which every partner sends eventually — is a no-op rather than
     * an error. The idempotency key is derived from the parcel and the event,
     * so the process inbox also dedupes a genuine redelivery.
     */
    private void advance(UUID orderId, List<String> events, String keyPrefix) {
        UUID processId = processes.startFor(orderId);
        for (String event : events) {
            FulfilmentState current = processes.currentState(orderId).orElseThrow();
            if (current.on(event).isPresent()) {
                processes.signal(processId,
                    new FulfilmentSignal(event, keyPrefix + ":" + event, Map.of()));
            }
        }
    }
}
