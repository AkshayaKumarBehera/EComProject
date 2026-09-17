package com.fashion.commerce.shared.outbox.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * One durable, at-least-once outbound event.
 *
 * <p>Written in the SAME transaction as the business change it describes. That
 * single property is the whole design: it makes "the order was placed but the
 * notification never sent" impossible rather than merely rare, and it removes
 * the need for a message broker until there is a consumer we do not own.
 */
@Entity
@Table(name = "outbox_event")
public class OutboxEvent {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "aggregate_type", nullable = false, length = 60) private String aggregateType;
    @Column(name = "aggregate_id",   nullable = false)              private UUID aggregateId;
    @Column(name = "event_type",     nullable = false, length = 80) private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(name = "created_at",   nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "processed_at")                                      private Instant processedAt;
    @Column(name = "attempts",     nullable = false)                    private int attempts;
    @Column(name = "next_attempt_at", nullable = false)                 private Instant nextAttemptAt;
    @Column(name = "last_error",   length = 1000)                       private String lastError;

    protected OutboxEvent() {}

    public OutboxEvent(String aggregateType, UUID aggregateId, String eventType, String payload) {
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
    }

    @PrePersist
    void stamp() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (nextAttemptAt == null) nextAttemptAt = now;
    }

    public UUID getId() { return id; }
    public String getAggregateType() { return aggregateType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getProcessedAt() { return processedAt; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getLastError() { return lastError; }

    public boolean isProcessed() { return processedAt != null; }

    public void markProcessed() { this.processedAt = Instant.now(); }

    /**
     * Records a failed dispatch and backs off exponentially, capped at 30 minutes.
     * Retained rather than deleted so a poison event can be inspected instead of
     * vanishing.
     */
    public void markFailed(String error) {
        this.attempts++;
        this.lastError = error != null && error.length() > 1000 ? error.substring(0, 1000) : error;
        long backoffSeconds = Math.min(1800L, (long) Math.pow(2, Math.min(attempts, 11)));
        this.nextAttemptAt = Instant.now().plusSeconds(backoffSeconds);
    }
}
