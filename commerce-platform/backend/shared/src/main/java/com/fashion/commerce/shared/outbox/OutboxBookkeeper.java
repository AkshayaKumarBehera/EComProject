package com.fashion.commerce.shared.outbox;

import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Records the outcome of a dispatch attempt, in its own transaction.
 *
 * <p>Necessary because a handler that fails inside a transactional service marks
 * the surrounding transaction rollback-only. Writing the attempt count and the
 * error into that same transaction is then impossible — the commit is refused —
 * so the retry accounting silently disappears and the dispatch cycle blows up
 * rather than backing the event off.
 *
 * <p>This only became visible once a handler failed <em>after</em> entering a
 * service; a handler that failed before touching one left no rollback-only mark
 * and appeared to work. That is the kind of difference that hides a defect until
 * production.
 */
@Component
public class OutboxBookkeeper {

    private final OutboxEventRepository events;

    OutboxBookkeeper(OutboxEventRepository events) { this.events = events; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(UUID eventId) {
        events.findById(eventId).ifPresent(e -> {
            e.markProcessed();
            events.save(e);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID eventId, String error) {
        events.findById(eventId).ifPresent(e -> {
            e.markFailed(error);
            events.save(e);
        });
    }
}
