package com.fashion.commerce.notification.domain;

import com.fashion.commerce.notification.api.NotificationRequest;
import com.fashion.commerce.notification.api.NotificationService;
import com.fashion.commerce.shared.outbox.OutboxEventHandler;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.UUID;

/**
 * Turns outbox events into messages.
 *
 * <p>This is where the OTP actually reaches a customer. Until the dispatcher and
 * these handlers existed, {@code OtpRequested} rows simply accumulated — the
 * code was generated and stored but never delivered, which is a system that
 * looks finished and cannot log anybody in.
 */
@Configuration
class NotificationEventHandlers {

    @Bean
    OutboxEventHandler otpRequestedHandler(NotificationService notifications, ObjectMapper json) {
        return handler("OtpRequested", (event, payload) -> {
            String purpose = payload.path("purpose").asText();
            notifications.send(new NotificationRequest(
                event.getAggregateId(),
                payload.path("identifier").asText(),
                payload.path("channel").asText("SMS"),
                templateFor(purpose),
                // The code is passed to the provider as a template variable and
                // never logged or persisted in the message body.
                Map.of("code", payload.path("code").asText(),
                       "expiresInMinutes", String.valueOf(
                           payload.path("expiresInSeconds").asLong(300) / 60)),
                "VERIFICATION", null));
        }, json);
    }

    @Bean
    OutboxEventHandler orderPlacedHandler(NotificationService notifications, ObjectMapper json) {
        return handler("OrderPlaced", (event, payload) -> notifications.send(new NotificationRequest(
            null,
            payload.path("customerContact").asText(""),
            "SMS",
            "ORDER_CONFIRMED",
            Map.of("orderNumber", payload.path("orderNumber").asText(),
                   "grandTotal", payload.path("grandTotal").asText()),
            "ORDER", UUID.fromString(payload.path("orderId").asText()))), json);
    }

    @Bean
    OutboxEventHandler customerRegisteredHandler(NotificationService notifications,
                                                 ObjectMapper json) {
        return handler("CustomerRegistered", (event, payload) -> notifications.send(
            new NotificationRequest(event.getAggregateId(),
                payload.path("phone").asText(), "SMS", "WELCOME",
                Map.of(), "CUSTOMER", event.getAggregateId())), json);
    }

    private static String templateFor(String purpose) {
        return switch (purpose) {
            case "LOGIN"              -> "OTP_LOGIN";
            case "REGISTRATION"       -> "OTP_REGISTRATION";
            case "PASSWORD_RESET"     -> "OTP_PASSWORD_RESET";
            case "GUEST_ORDER_ACCESS" -> "OTP_GUEST_ORDER";
            default -> throw new IllegalArgumentException("Unknown OTP purpose " + purpose);
        };
    }

    @FunctionalInterface
    private interface PayloadHandler {
        void handle(OutboxEvent event, JsonNode payload);
    }

    private static OutboxEventHandler handler(String type, PayloadHandler delegate,
                                              ObjectMapper json) {
        return new OutboxEventHandler() {
            @Override public String eventType() { return type; }
            @Override public void handle(OutboxEvent event) {
                try {
                    delegate.handle(event, json.readTree(event.getPayload()));
                } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                    throw new IllegalStateException(
                        "Unreadable payload on outbox event " + event.getId(), e);
                }
            }
        };
    }
}
