package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.FulfilmentProcessService;
import com.fashion.commerce.sales.api.FulfilmentSignal;
import com.fashion.commerce.shared.outbox.OutboxEventHandler;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.UUID;

/**
 * Turns payment outcomes into fulfilment transitions.
 *
 * <p>This is the seam that keeps payment and fulfilment independent: payment
 * publishes what happened to the money and knows nothing about order states,
 * while fulfilment decides what that means for the order and knows nothing about
 * gateways. The outbox in between makes the signal durable, so a fulfilment
 * failure cannot lose an authorisation that already took the customer's money.
 */
@Configuration
class PaymentOutcomeHandlers {

    @Bean
    OutboxEventHandler paymentAuthorizedHandler(FulfilmentProcessService processes,
                                                ObjectMapper json) {
        return signalling("PaymentAuthorized", "PAYMENT_AUTHORIZED", processes, json);
    }

    @Bean
    OutboxEventHandler paymentFailedHandler(FulfilmentProcessService processes, ObjectMapper json) {
        return signalling("PaymentFailed", "PAYMENT_FAILED", processes, json);
    }

    @Bean
    OutboxEventHandler paymentPendingHandler(FulfilmentProcessService processes, ObjectMapper json) {
        return signalling("PaymentPending", "PAYMENT_PENDING", processes, json);
    }

    private static OutboxEventHandler signalling(String eventType, String signalName,
                                                 FulfilmentProcessService processes,
                                                 ObjectMapper json) {
        return new OutboxEventHandler() {
            @Override public String eventType() { return eventType; }

            @Override public void handle(OutboxEvent event) {
                JsonNode payload = read(event, json);
                UUID orderId = UUID.fromString(payload.path("orderId").asText());

                // The process may not exist yet: OrderPlaced and the payment
                // outcome are independent events with no guaranteed order between
                // them. Starting is idempotent, so doing it here is safe and
                // removes the ordering assumption entirely.
                UUID processId = processes.startFor(orderId);

                // The transaction id is the natural dedup key — the same payment
                // outcome redelivered must not transition the order twice.
                processes.signal(processId, new FulfilmentSignal(signalName,
                    payload.path("transactionId").asText(), Map.of()));
            }
        };
    }

    private static JsonNode read(OutboxEvent event, ObjectMapper json) {
        try {
            return json.readTree(event.getPayload());
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Unreadable payload on event " + event.getId(), e);
        }
    }
}
