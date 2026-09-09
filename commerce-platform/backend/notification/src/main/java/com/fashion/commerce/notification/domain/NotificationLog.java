package com.fashion.commerce.notification.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A record of every send attempt.
 *
 * <p>Written whether the send succeeds or fails. "Did the customer get the OTP?"
 * is the most common support question in an OTP-first storefront, and it is
 * unanswerable without this row.
 */
@Entity
@Table(name = "notification_log")
public class NotificationLog {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "customer_id")                                private UUID customerId;
    @Column(name = "recipient",     nullable = false, length = 254) private String recipient;
    @Column(name = "channel",       nullable = false, length = 20)  private String channel;
    @Column(name = "template_code", nullable = false, length = 80)  private String templateCode;
    @Column(name = "reference_type", length = 30)                private String referenceType;
    @Column(name = "reference_id")                               private UUID referenceId;

    @Column(name = "status", nullable = false, length = 20)      private String status = "QUEUED";
    @Column(name = "provider_message_id", length = 200)          private String providerMessageId;
    @Column(name = "error", length = 500)                        private String error;
    @Column(name = "sent_at")                                    private Instant sentAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected NotificationLog() {}

    public NotificationLog(UUID customerId, String recipient, String channel,
                           String templateCode, String referenceType, UUID referenceId) {
        this.customerId = customerId;
        this.recipient = recipient;
        this.channel = channel;
        this.templateCode = templateCode;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
    }

    @PrePersist void stamp() { if (createdAt == null) createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getStatus() { return status; }
    public String getChannel() { return channel; }
    public String getRecipient() { return recipient; }
    public String getTemplateCode() { return templateCode; }
    public String getProviderMessageId() { return providerMessageId; }
    public String getError() { return error; }

    public void markSent(String providerMessageId) {
        this.status = "SENT";
        this.providerMessageId = providerMessageId;
        this.sentAt = Instant.now();
    }

    public void markFailed(String error) {
        this.status = "FAILED";
        this.error = error != null && error.length() > 500 ? error.substring(0, 500) : error;
    }

    /** Suppressed by consent or preference — an outcome, not a failure. */
    public void markSuppressed(String reason) {
        this.status = "SUPPRESSED";
        this.error = reason;
    }
}
