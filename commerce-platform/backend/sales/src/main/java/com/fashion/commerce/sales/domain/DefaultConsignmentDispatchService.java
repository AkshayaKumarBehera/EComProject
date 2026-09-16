package com.fashion.commerce.sales.domain;

import com.fashion.commerce.inventory.api.FulfilmentSource;
import com.fashion.commerce.inventory.api.FulfilmentSourceService;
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

    DefaultConsignmentDispatchService(CustomerOrderRepository orders, FulfilmentSourceService sources,
                                      FulfilmentDispatcherRegistry dispatchers,
                                      FulfilmentProcessService processes) {
        this.orders = orders;
        this.sources = sources;
        this.dispatchers = dispatchers;
        this.processes = processes;
    }

    @Override
    @Transactional
    public DispatchView dispatch(DispatchCommand command) {
        CustomerOrder order = orders.findByOrderNumber(command.orderNumber())
            .orElseThrow(() -> BusinessException.notFound("Order", command.orderNumber()));
        Consignment consignment = order.getConsignments().stream()
            .filter(c -> c.getCode().equals(command.consignmentCode()))
            .findFirst()
            .orElseThrow(() -> BusinessException.notFound("Consignment", command.consignmentCode()));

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
        }

        return view(consignment, source);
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
