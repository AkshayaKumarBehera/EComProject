package com.fashion.commerce.payment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One immutable line of the payment ledger.
 *
 * <p>There are no setters. Every interaction with the provider — accepted,
 * declined, or errored — is a new row, so the history of an order's money is
 * reconstructible without inference. Correcting a payment means appending the
 * correction, exactly as in double-entry bookkeeping.
 */
@Entity
@Table(name = "payment_transaction_entry")
public class PaymentTransactionEntry {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, updatable = false)
    private PaymentTransaction transaction;

    @Column(name = "entry_type", nullable = false, updatable = false, length = 20) private String entryType;
    @Column(name = "amount",     nullable = false, updatable = false) private BigDecimal amount;
    @Column(name = "outcome",    nullable = false, updatable = false, length = 10) private String outcome;

    /** The idempotency key sent to the gateway; unique per transaction. */
    @Column(name = "request_id", nullable = false, updatable = false, length = 120) private String requestId;

    @Column(name = "gateway_reference", updatable = false, length = 200) private String gatewayReference;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "properties", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String properties = "{}";

    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected PaymentTransactionEntry() {}

    PaymentTransactionEntry(PaymentTransaction transaction, String entryType, BigDecimal amount,
                            String outcome, String requestId, String gatewayReference,
                            String properties) {
        this.transaction = transaction;
        this.entryType = entryType;
        this.amount = amount;
        this.outcome = outcome;
        this.requestId = requestId;
        this.gatewayReference = gatewayReference;
        if (properties != null) this.properties = properties;
    }

    @PrePersist void stamp() { if (createdAt == null) createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getEntryType() { return entryType; }
    public BigDecimal getAmount() { return amount; }
    public String getOutcome() { return outcome; }
    public String getRequestId() { return requestId; }
    public String getGatewayReference() { return gatewayReference; }
    public String getProperties() { return properties; }
    public Instant getCreatedAt() { return createdAt; }
}
