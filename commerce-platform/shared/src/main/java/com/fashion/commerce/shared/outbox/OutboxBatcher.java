package com.fashion.commerce.shared.outbox;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.*;

/**
 * Accumulates change announcements for the life of a transaction and emits one
 * per aggregate just before it commits.
 *
 * <p>A single logical edit touches many rows — publishing a product validates
 * its attributes, activates it and writes a visibility row; repricing a style
 * writes a row per SKU. Announcing each mutation separately puts several outbox
 * rows behind one edit and causes the consumer to rebuild the same projection
 * several times. At import scale that is the difference between fifty thousand
 * events and three hundred thousand.
 *
 * <p>A change is not real until its transaction commits, so one commit is the
 * correct unit of announcement. The flush runs in {@code beforeCommit}, which is
 * still inside the transaction — {@link OutboxWriter} requires that, and an
 * announcement written after the commit could survive a change that did not.
 *
 * <p>Instances are stateless and safe to share: the batch itself is bound to the
 * current transaction, keyed by the instance, so two batchers on one thread do
 * not see each other's work.
 */
public final class OutboxBatcher {

    /** Receives one call per aggregate at flush time. */
    @FunctionalInterface
    public interface Flush {
        void emit(UUID aggregateId, String label, Set<String> reasons);
    }

    private final Flush flush;
    private final String description;

    public OutboxBatcher(String description, Flush flush) {
        this.description = description;
        this.flush = flush;
    }

    /**
     * Notes that an aggregate changed. {@code label} is a human-readable
     * identifier carried into the payload; {@code reason} says what changed and
     * is merged with any others recorded in the same transaction.
     */
    public void record(UUID aggregateId, String label, String reason) {
        batch().record(aggregateId, label, reason);
    }

    private Batch batch() {
        Batch existing = (Batch) TransactionSynchronizationManager.getResource(this);
        if (existing != null) return existing;

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // The same rule OutboxWriter enforces, raised where the caller can
            // act on it: an announcement outside a transaction would be durable
            // independently of the change it describes.
            throw new IllegalStateException(
                description + " must be announced inside a transaction");
        }

        Batch created = new Batch();
        TransactionSynchronizationManager.bindResource(this, created);
        TransactionSynchronizationManager.registerSynchronization(new Flusher(created));
        return created;
    }

    private static final class Batch {
        private final Map<UUID, String> labels = new LinkedHashMap<>();
        private final Map<UUID, Set<String>> reasons = new LinkedHashMap<>();

        void record(UUID aggregateId, String label, String reason) {
            labels.put(aggregateId, label);
            reasons.computeIfAbsent(aggregateId, k -> new LinkedHashSet<>()).add(reason);
        }
    }

    private final class Flusher implements TransactionSynchronization {

        private final Batch batch;

        Flusher(Batch batch) { this.batch = batch; }

        @Override
        public void beforeCommit(boolean readOnly) {
            if (readOnly) return;
            batch.reasons.forEach((aggregateId, reasons) ->
                flush.emit(aggregateId, batch.labels.get(aggregateId), reasons));
        }

        @Override
        public void afterCompletion(int status) {
            // Unbound whatever the outcome. A rolled-back transaction announced
            // nothing, which is the point — but leaving the batch bound would
            // leak it into the next transaction on this thread.
            TransactionSynchronizationManager.unbindResourceIfPossible(OutboxBatcher.this);
        }
    }
}
