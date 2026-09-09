package com.fashion.commerce.sales.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * An inbound event, recorded before it is acted on.
 *
 * <p>The row is the idempotency guard: {@code (process_id, event_name, event_key)}
 * is unique, so a webhook redelivered by its provider collides on insert instead
 * of advancing the process a second time. Recording first and acting after is
 * deliberate — the reverse order leaves a window where a duplicate arrives while
 * the first is still in flight.
 */
@Entity
@Table(name = "process_event_inbox")
public class ProcessEventInbox {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "process_id", nullable = false)          private UUID processId;
    @Column(name = "event_name", nullable = false, length = 120) private String eventName;
    @Column(name = "event_key",  length = 200)              private String eventKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private String payload = "{}";

    @Column(name = "received_at", nullable = false) private Instant receivedAt;
    @Column(name = "consumed_at")                   private Instant consumedAt;
    @Column(name = "resulting_state", length = 60)  private String resultingState;

    protected ProcessEventInbox() {}

    public ProcessEventInbox(UUID processId, String eventName, String eventKey, String payload) {
        this.processId = processId;
        this.eventName = eventName;
        this.eventKey = eventKey;
        this.payload = payload;
    }

    @PrePersist void stamp() { if (receivedAt == null) receivedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getEventName() { return eventName; }
    public String getEventKey() { return eventKey; }
    public Instant getConsumedAt() { return consumedAt; }
    public String getResultingState() { return resultingState; }

    public void consumed(String resultingState) {
        this.consumedAt = Instant.now();
        this.resultingState = resultingState;
    }
}
