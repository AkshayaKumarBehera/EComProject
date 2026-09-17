package com.fashion.commerce.shared.outbox;

import com.fashion.commerce.shared.outbox.domain.OutboxEvent;

/**
 * Sends every durable outbox event to an external event transport.
 *
 * <p>Publishers are deliberately invoked by the outbox processor, never by a
 * domain service. A transport failure therefore leaves the outbox row pending
 * for its normal retry/backoff policy; it can never roll back an already
 * committed customer order.
 */
public interface OutboxEventPublisher {

    void publish(OutboxEvent event);
}
