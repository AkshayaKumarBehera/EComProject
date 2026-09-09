package com.fashion.commerce.sales.api;

import java.util.Map;

/**
 * An inbound event that may advance a fulfilment process.
 *
 * <p>{@code eventKey} is the sender's own identifier for this delivery — a
 * payment provider's event id, a courier's callback id. It is what makes a
 * redelivered webhook a duplicate rather than a second transition, so it should
 * be supplied whenever the source has one.
 */
public record FulfilmentSignal(String eventName, String eventKey, Map<String, String> payload) {

    public FulfilmentSignal {
        if (eventName == null || eventName.isBlank()) {
            throw new IllegalArgumentException("eventName is required");
        }
        if (payload == null) payload = Map.of();
    }

    public static FulfilmentSignal of(String eventName, String eventKey) {
        return new FulfilmentSignal(eventName, eventKey, Map.of());
    }
}
