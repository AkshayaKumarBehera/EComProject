package com.fashion.commerce.shared.outbox;

import com.fashion.commerce.shared.outbox.domain.OutboxEvent;

/**
 * Handles one kind of outbox event.
 *
 * <p>Delivery is at-least-once, so every implementation must be idempotent:
 * a handler that ran, succeeded, and then failed to be marked processed will
 * run again. Sending an email twice is a nuisance; charging a card twice is not,
 * which is why the contract is stated here rather than assumed.
 */
public interface OutboxEventHandler {

    String eventType();

    void handle(OutboxEvent event);
}
