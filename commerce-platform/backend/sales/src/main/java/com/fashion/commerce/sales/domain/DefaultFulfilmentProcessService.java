package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.sales.persistence.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultFulfilmentProcessService implements FulfilmentProcessService {

    private final FulfilmentProcessRepository processes;
    private final ProcessEventInboxRepository inbox;
    private final CustomerOrderRepository orders;
    private final OutboxWriter outbox;
    private final ObjectMapper json;

    DefaultFulfilmentProcessService(FulfilmentProcessRepository processes,
                                    ProcessEventInboxRepository inbox,
                                    CustomerOrderRepository orders,
                                    OutboxWriter outbox, ObjectMapper json) {
        this.processes = processes;
        this.inbox = inbox;
        this.orders = orders;
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    @Transactional
    public UUID startFor(UUID orderId) {
        // Idempotent because the OrderPlaced event is delivered at-least-once:
        // a redelivery must find the existing process rather than fork a second.
        return processes.findByOrderId(orderId)
            .map(FulfilmentProcess::getId)
            .orElseGet(() -> {
                orders.findById(orderId)
                    .orElseThrow(() -> BusinessException.notFound("Order", orderId));
                return processes.save(
                    new FulfilmentProcess(orderId, "default-order-process")).getId();
            });
    }

    @Override
    @Transactional
    public void park(UUID processId) {
        processes.findForUpdate(processId)
            .orElseThrow(() -> BusinessException.notFound("FulfilmentProcess", processId))
            .park();
    }

    @Override
    @Transactional
    public FulfilmentState signal(UUID processId, FulfilmentSignal signal) {
        FulfilmentProcess process = processes.findForUpdate(processId)
            .orElseThrow(() -> BusinessException.notFound("FulfilmentProcess", processId));

        // Duplicate delivery: return the state the first one produced rather than
        // applying the transition again. Checked before the transition, and backed
        // by a unique index for the case where two arrive at the same instant.
        if (signal.eventKey() != null) {
            Optional<ProcessEventInbox> seen = inbox.findByProcessIdAndEventNameAndEventKey(
                processId, signal.eventName(), signal.eventKey());
            if (seen.isPresent()) return process.getCurrentState();
        }

        FulfilmentState from = process.getCurrentState();
        FulfilmentState to = from.on(signal.eventName())
            .orElseThrow(() -> BusinessException.conflict("fulfilment.illegal_transition",
                "%s is not accepted in state %s (accepted: %s)".formatted(
                    signal.eventName(), from, String.join(", ", from.acceptedEvents()))));

        ProcessEventInbox record = inbox.save(new ProcessEventInbox(processId,
            signal.eventName(), signal.eventKey(), writePayload(signal.payload())));

        process.moveTo(to);
        record.consumed(to.name());

        // The parcel carries its own timestamps: the return window runs from
        // delivery, and the process alone cannot say when that was.
        orders.findById(process.getOrderId()).ifPresent(order ->
            order.getConsignments().forEach(c -> c.stamp(to.name(), Instant.now())));

        // Emitted so downstream effects — customer notification, courier booking,
        // analytics — hang off the transition rather than off whoever caused it.
        outbox.publish("FULFILMENT", process.getOrderId(), "FulfilmentStateChanged", Map.of(
            "orderId", process.getOrderId().toString(),
            "processId", processId.toString(),
            "from", from.name(),
            "to", to.name(),
            "event", signal.eventName()));

        return to;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FulfilmentState> currentState(UUID orderId) {
        return processes.findByOrderId(orderId).map(FulfilmentProcess::getCurrentState);
    }

    private String writePayload(Map<String, String> payload) {
        try {
            return json.writeValueAsString(payload);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Signal payload is not serialisable", e);
        }
    }
}
