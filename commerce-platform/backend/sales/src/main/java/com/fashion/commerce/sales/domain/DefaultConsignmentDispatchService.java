package com.fashion.commerce.sales.domain;

import com.fashion.commerce.inventory.api.FulfilmentSource;
import com.fashion.commerce.inventory.api.FulfilmentSourceService;
import com.fashion.commerce.inventory.api.WarehouseDirectory;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.sales.domain.dispatch.FulfilmentDispatcherRegistry;
import com.fashion.commerce.sales.persistence.CustomerOrderRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultConsignmentDispatchService implements ConsignmentDispatchService {

    /**
     * Dispatch is only meaningful once the money is secured and before the
     * parcel has gone. Checked before the partner is called, not after: a
     * rejected order must never result in a real booking at a 3PL that then
     * has to be cancelled by phone.
     */
    private static final Set<FulfilmentState> DISPATCHABLE =
        Set.of(FulfilmentState.CONFIRMED, FulfilmentState.ALLOCATED, FulfilmentState.PICKED);

    /** The path from "paid" to "gone", in the order the state machine accepts it. */
    private static final List<String> TO_SHIPPED = List.of("ALLOCATED", "PICKED", "SHIPPED");

    private final CustomerOrderRepository orders;
    private final FulfilmentSourceService sources;
    private final FulfilmentDispatcherRegistry dispatchers;
    private final FulfilmentProcessService processes;
    private final WarehouseDirectory warehouses;

    DefaultConsignmentDispatchService(CustomerOrderRepository orders, FulfilmentSourceService sources,
                                      FulfilmentDispatcherRegistry dispatchers,
                                      FulfilmentProcessService processes,
                                      WarehouseDirectory warehouses) {
        this.orders = orders;
        this.sources = sources;
        this.dispatchers = dispatchers;
        this.processes = processes;
        this.warehouses = warehouses;
    }

    @Override
    @Transactional
    public DispatchView source(String orderNumber, String consignmentCode, String warehouseCode) {
        CustomerOrder order = requireOrder(orderNumber);
        Consignment consignment = requireConsignment(order, consignmentCode);
        if (consignment.getWarehouseId() != null) {
            throw BusinessException.conflict("fulfilment.already_sourced",
                "Consignment " + consignmentCode + " is already sourced");
        }
        var warehouse = warehouses.byCode(warehouseCode)
            .orElseThrow(() -> BusinessException.notFound("Warehouse", warehouseCode));
        consignment.assignWarehouse(warehouse.id());
        return new DispatchView(consignment.getCode(), consignment.getStatus(),
            null, null, null, consignment.getCarrier(), consignment.getTrackingId());
    }

    @Override
    @Transactional
    public DispatchView prepare(String orderNumber, String consignmentCode) {
        CustomerOrder order = requireOrder(orderNumber);
        Consignment consignment = requireConsignment(order, consignmentCode);
        requireSourced(consignment);
        if (consignment.isDispatched()) {
            throw BusinessException.conflict("fulfilment.already_dispatched",
                "Consignment " + consignmentCode + " has already gone");
        }
        requireDispatchableState(order);

        FulfilmentSource source = sources.forWarehouse(consignment.getWarehouseId());
        var dispatcher = dispatchers.resolve(source.fulfilmentMode());
        if (!dispatcher.supportsTwoPhaseDispatch()) {
            throw BusinessException.unprocessable("fulfilment.single_phase_source",
                "%s dispatches in a single step — dispatch it rather than preparing it"
                    .formatted(source.fulfilmentMode()));
        }

        DispatchResult result = dispatcher.prepare(toRequest(order, consignment, source,
            new DispatchCommand(orderNumber, consignmentCode, null, null),
            "prepare:" + consignment.getCode()));
        if (!result.isAccepted()) {
            throw BusinessException.unprocessable("fulfilment.prepare_refused",
                describe(source, result));
        }

        consignment.recordPreparation(source.fulfilmentMode(),
            source.partner() == null ? null : source.partner().id(), result.partnerReference());
        // Staged at the operator, waiting on our own release — not on theirs.
        processes.park(processes.startFor(order.getId()));
        return view(consignment, source);
    }

    @Override
    @Transactional
    public DispatchView dispatch(DispatchCommand command) {
        CustomerOrder order = requireOrder(command.orderNumber());
        Consignment consignment = requireConsignment(order, command.consignmentCode());

        requireSourced(consignment);
        if ("CANCELLED".equals(consignment.getStatus())) {
            throw BusinessException.conflict("fulfilment.cancelled",
                "Consignment " + consignment.getCode() + " was cancelled");
        }
        if (consignment.isDispatched()) {
            throw BusinessException.conflict("fulfilment.already_dispatched",
                "Consignment " + consignment.getCode() + " was already dispatched");
        }
        requireDispatchableState(order);

        FulfilmentSource source = sources.forWarehouse(consignment.getWarehouseId());
        // The idempotency key is the parcel itself: a retried click, or a
        // retried delivery of the same instruction, must never book twice.
        String idempotencyKey = "dispatch:" + consignment.getCode();

        DispatchResult result = dispatchers.resolve(source.fulfilmentMode())
            .dispatch(toRequest(order, consignment, source, command, idempotencyKey));

        if (!result.isAccepted()) {
            throw BusinessException.unprocessable("fulfilment.dispatch_refused",
                describe(source, result));
        }

        consignment.recordDispatch(source.fulfilmentMode(),
            source.partner() == null ? null : source.partner().id(),
            result.partnerReference(), result.carrier(), result.trackingId(), Instant.now());

        // ACCEPTED_PENDING is deliberately not SHIPPED. A vendor that has
        // acknowledged an order but not labelled it has not put anything on the
        // road, and marking it shipped here would both mislead the customer and
        // trip PaymentCaptureOnDispatch into taking money for a parcel that may
        // still be refused. The vendor's own callback advances it (see
        // ConsignmentTrackingService).
        if (result.outcome() == DispatchResult.Outcome.ACCEPTED) {
            advanceToShipped(order, idempotencyKey);
        } else {
            // ACCEPTED_PENDING: the vendor has it but has not labelled it.
            // Parked rather than left at RUNNING so an order waiting on someone
            // else is distinguishable from one nobody has picked up — they were
            // identical on every operator queue before this.
            processes.park(processes.startFor(order.getId()));
        }

        return view(consignment, source);
    }

    private void requireSourced(Consignment consignment) {
        if (consignment.getWarehouseId() == null) {
            // A back order, created when a warehouse short-shipped. Nobody has
            // found stock for these units yet, so there is no source to call.
            throw BusinessException.unprocessable("fulfilment.not_sourced",
                "Consignment " + consignment.getCode()
                    + " has no warehouse — source it before dispatching");
        }
    }

    private CustomerOrder requireOrder(String orderNumber) {
        return orders.findByOrderNumber(orderNumber)
            .orElseThrow(() -> BusinessException.notFound("Order", orderNumber));
    }

    private Consignment requireConsignment(CustomerOrder order, String consignmentCode) {
        return order.getConsignments().stream()
            .filter(c -> c.getCode().equals(consignmentCode))
            .findFirst()
            .orElseThrow(() -> BusinessException.notFound("Consignment", consignmentCode));
    }

    private void requireDispatchableState(CustomerOrder order) {
        FulfilmentState state = processes.currentState(order.getId())
            .orElseThrow(() -> BusinessException.unprocessable("fulfilment.no_process",
                "Order " + order.getOrderNumber() + " has no fulfilment process to dispatch against"));
        if (!DISPATCHABLE.contains(state)) {
            throw BusinessException.unprocessable("fulfilment.not_dispatchable",
                "An order in state " + state + " cannot be dispatched");
        }
    }

    /**
     * Walks the real transition table rather than forcing a jump to SHIPPED:
     * each step is signalled only if the current state actually accepts it, so
     * a consignment dispatched from CONFIRMED passes through ALLOCATED and
     * PICKED exactly as one dispatched from PICKED skips both.
     */
    private void advanceToShipped(CustomerOrder order, String idempotencyKey) {
        UUID processId = processes.startFor(order.getId());   // idempotent: returns the existing one

        // An order ships when all of it ships. A back order created by a
        // short-shipping warehouse leaves a second parcel still owed, and
        // reporting the order shipped on the strength of the first would both
        // mislead the customer and capture payment for goods nobody has sourced.
        boolean everyParcelDispatched = order.getConsignments().stream()
            .filter(c -> !"CANCELLED".equals(c.getStatus()))
            .allMatch(Consignment::isDispatched);
        if (!everyParcelDispatched) {
            processes.park(processId);
            return;
        }

        for (String event : TO_SHIPPED) {
            FulfilmentState current = processes.currentState(order.getId()).orElseThrow();
            if (current.on(event).isPresent()) {
                processes.signal(processId,
                    new FulfilmentSignal(event, idempotencyKey + ":" + event, Map.of()));
            }
        }
    }

    private DispatchRequest toRequest(CustomerOrder order, Consignment consignment,
                                      FulfilmentSource source, DispatchCommand command,
                                      String idempotencyKey) {
        DispatchRequest.PartnerEndpoint partner = source.partner() == null ? null
            : new DispatchRequest.PartnerEndpoint(source.partner().code(),
                source.partner().endpointUrl(), source.partner().credentialsRef());

        DispatchRequest.ShipTo shipTo = new DispatchRequest.ShipTo(order.getShipRecipientName(),
            order.getShipPhone(), order.getShipLine1(), order.getShipLine2(), order.getShipCity(),
            order.getShipStateCode(), order.getShipPostalCode(), "IN");

        List<DispatchRequest.Line> lines = consignment.getEntries().stream()
            .map(entry -> new DispatchRequest.Line(entry.getOrderEntry().getSku(),
                entry.getOrderEntry().getProductName(), entry.getQuantity()))
            .toList();

        return new DispatchRequest(consignment.getId(), consignment.getCode(), order.getOrderNumber(),
            source.warehouseId(), source.warehouseCode(), partner, shipTo, lines,
            command.carrier(), command.trackingId(), idempotencyKey);
    }

    private static String describe(FulfilmentSource source, DispatchResult result) {
        String who = source.partner() == null ? source.warehouseCode() : source.partner().code();
        return "%s refused this consignment: %s".formatted(who,
            result.errorMessage() == null ? result.errorCode() : result.errorMessage());
    }

    private static DispatchView view(Consignment consignment, FulfilmentSource source) {
        return new DispatchView(consignment.getCode(), consignment.getStatus(),
            consignment.getFulfilmentMode(),
            source.partner() == null ? null : source.partner().code(),
            consignment.getPartnerReference(), consignment.getCarrier(), consignment.getTrackingId());
    }
}
