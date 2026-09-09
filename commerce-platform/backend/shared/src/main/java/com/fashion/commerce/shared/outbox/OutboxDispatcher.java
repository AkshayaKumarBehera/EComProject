package com.fashion.commerce.shared.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Polls the outbox and hands each due event to its handler.
 *
 * <p>Deliberately a poller rather than a broker consumer. There is no broker in
 * this system yet, and the outbox already provides durability; adding Kafka
 * would buy throughput this system does not need while adding a stateful cluster
 * to operate through the riskiest phase of the migration. Publishing these rows
 * to a broker later changes this class alone.
 */
@Component
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxEventProcessor processor;

    public OutboxDispatcher(OutboxEventProcessor processor) { this.processor = processor; }

    // initialDelay matters as well as fixedDelay: without it the first cycle runs
    // the instant the context is ready, before the application is warm — and in
    // tests, before the class that owns the data has finished with it.
    @Scheduled(fixedDelayString = "${commerce.outbox.poll-interval:2000}",
               initialDelayString = "${commerce.outbox.initial-delay:5000}")
    public void poll() {
        try {
            drain();
        } catch (RuntimeException e) {
            // A scheduled method that throws can be silently unscheduled, so the
            // poller must survive a transient database failure rather than die.
            log.error("Outbox dispatch cycle failed", e);
        }
    }

    /** Runs one full cycle. Tests drive this directly instead of waiting on the clock. */
    public int drain() {
        int handled = 0;
        for (UUID id : processor.claimDue(BATCH_SIZE)) {
            if (processor.processOne(id)) handled++;
        }
        return handled;
    }
}
