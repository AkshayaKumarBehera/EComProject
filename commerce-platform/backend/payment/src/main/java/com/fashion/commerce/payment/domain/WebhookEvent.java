package com.fashion.commerce.payment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * A provider callback, landed before it is acted on.
 *
 * <p>Land-then-process, not process-then-land. Recording the payload first means
 * a handler that crashes leaves evidence of what arrived; acting first and
 * recording after loses the event exactly when it is most needed. The unique
 * {@code (source, event_key)} is the deduplication guard — payment providers
 * retry, sometimes for days.
 */
@Entity
@Table(name = "webhook_event")
public class WebhookEvent {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "source",    nullable = false, length = 60)  private String source;
    @Column(name = "event_key", nullable = false, length = 200) private String eventKey;
    @Column(name = "event_type", length = 120)                  private String eventType;
    @Column(name = "merchant_account_id")                       private UUID merchantAccountId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(name = "received_at", nullable = false) private Instant receivedAt;
    @Column(name = "processed_at")                  private Instant processedAt;
    @Column(name = "status", nullable = false, length = 20) private String status = "RECEIVED";

    protected WebhookEvent() {}

    public WebhookEvent(String source, String eventKey, String eventType,
                        UUID merchantAccountId, String payload) {
        this.source = source;
        this.eventKey = eventKey;
        this.eventType = eventType;
        this.merchantAccountId = merchantAccountId;
        this.payload = payload;
    }

    @PrePersist void stamp() { if (receivedAt == null) receivedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getEventKey() { return eventKey; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public boolean isProcessed() { return processedAt != null; }

    public void markProcessed() { this.status = "PROCESSED"; this.processedAt = Instant.now(); }
    public void markIgnored()   { this.status = "IGNORED";   this.processedAt = Instant.now(); }
    public void markFailed()    { this.status = "FAILED"; }
}
