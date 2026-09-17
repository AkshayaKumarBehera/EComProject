package com.fashion.commerce.shared.outbox;

import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Claims and processes individual outbox events.
 *
 * <p>Separate from {@link OutboxDispatcher} because {@code REQUIRES_NEW} is
 * applied by the Spring proxy: calling these methods from the same bean would
 * join the caller's transaction and defeat the isolation that keeps one poison
 * event from rolling back the rest of its batch.
 */
@Component
public class OutboxEventProcessor {

    private static final Logger log = LoggerFactory.getLogger(OutboxEventProcessor.class);

    private final OutboxEventRepository events;
    private final OutboxBookkeeper bookkeeper;
    private final Map<String, List<OutboxEventHandler>> handlers;
    private final List<OutboxEventPublisher> publishers;

    public OutboxEventProcessor(OutboxEventRepository events, OutboxBookkeeper bookkeeper,
                                List<OutboxEventHandler> handlers,
                                List<OutboxEventPublisher> publishers) {
        this.events = events;
        this.bookkeeper = bookkeeper;
        this.publishers = List.copyOf(publishers);
        // One event fans out to many handlers: OrderPlaced both starts the
        // fulfilment process and sends the confirmation.
        this.handlers = handlers.stream()
            .collect(java.util.stream.Collectors.groupingBy(OutboxEventHandler::eventType));
    }

    /**
     * Not read-only: the claim query takes {@code FOR UPDATE SKIP LOCKED}, and
     * PostgreSQL refuses a row lock inside a read-only transaction.
     */
    @Transactional
    public List<UUID> claimDue(int batchSize) {
        return events.claimDue(Instant.now(), Limit.of(batchSize)).stream()
            .map(OutboxEvent::getId).toList();
    }

    /**
     * @return true when the event was handled and marked processed
     *
     * <p>The outcome is recorded through {@link OutboxBookkeeper} in a fresh
     * transaction rather than here, because a handler that fails inside a
     * transactional service leaves this one rollback-only and unable to commit
     * its own bookkeeping.
     */
    public boolean processOne(UUID eventId) {
        try {
            runHandlers(eventId);
        } catch (RuntimeException e) {
            log.warn("Outbox event {} failed: {}", eventId, e.toString());
            bookkeeper.recordFailure(eventId, e.getClass().getSimpleName() + ": " + e.getMessage());
            return false;
        }
        bookkeeper.recordSuccess(eventId);
        return true;
    }

    /**
     * All handlers for the event run in one transaction, and a retry re-runs all
     * of them — which is why the handler contract requires idempotence rather
     * than merely recommending it.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void runHandlers(UUID eventId) {
        OutboxEvent event = events.findById(eventId).orElse(null);
        if (event == null || event.isProcessed()) return;

        // The external transport is part of the same at-least-once delivery
        // attempt as local projections. If SNS/SQS is unavailable, throwing
        // here preserves the row for retry instead of silently losing it.
        for (OutboxEventPublisher publisher : publishers) publisher.publish(event);

        List<OutboxEventHandler> forType = handlers.getOrDefault(event.getEventType(), List.of());
        if (forType.isEmpty()) {
            // Retired rather than retried forever. Rows are retained, so deploying
            // a handler later and clearing processed_at replays them — a deliberate
            // operator action rather than an accident.
            log.warn("No handler for outbox event type {}; marking processed", event.getEventType());
            return;
        }
        for (OutboxEventHandler handler : forType) {
            handler.handle(event);
        }
    }
}
