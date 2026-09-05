package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.FulfilmentProcessService;
import com.fashion.commerce.shared.outbox.OutboxEventHandler;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Starts the fulfilment process when an order is placed.
 *
 * <p>Driven by the outbox rather than called inline from placement, so a failure
 * to start the process cannot fail the order the customer just paid for. The
 * event is durable, so the process starts eventually even if this handler is
 * broken at the moment of placement.
 */
@Component
class OrderPlacedProcessStarter implements OutboxEventHandler {

    private final FulfilmentProcessService processes;
    private final ObjectMapper json;

    OrderPlacedProcessStarter(FulfilmentProcessService processes, ObjectMapper json) {
        this.processes = processes;
        this.json = json;
    }

    @Override
    public String eventType() { return "OrderPlaced"; }

    @Override
    public void handle(OutboxEvent event) {
        try {
            UUID orderId = UUID.fromString(
                json.readTree(event.getPayload()).path("orderId").asText());
            processes.startFor(orderId);   // idempotent, so redelivery is harmless
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Unreadable OrderPlaced payload", e);
        }
    }
}
