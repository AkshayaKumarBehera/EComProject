package com.fashion.commerce.user.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A one-time code: OTP login, registration, password reset, guest order access.
 *
 * <p>Only the hash is stored. A 6-digit OTP has poor entropy, so it is hashed
 * with a deliberately slow algorithm — a fast hash would make a leaked table
 * trivially reversible. The real defences remain short expiry, a strict attempt
 * cap, and a request cooldown; the hash is the layer that survives a database
 * disclosure.
 */
@Entity
@Table(name = "verification_token")
public class VerificationToken {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "identifier", nullable = false, length = 254) private String identifier;
    @Column(name = "customer_id")                                private UUID customerId;
    @Column(name = "purpose", nullable = false, length = 30)     private String purpose;
    @Column(name = "token_hash", nullable = false, length = 200) private String tokenHash;

    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "failed_attempts", nullable = false) private int failedAttempts;
    @Column(name = "consumed_at")                  private Instant consumedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected VerificationToken() {}

    public VerificationToken(String identifier, UUID customerId, String purpose,
                             String tokenHash, Instant expiresAt) {
        this.identifier = identifier;
        this.customerId = customerId;
        this.purpose = purpose;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    @PrePersist void stamp() { if (createdAt == null) createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getIdentifier() { return identifier; }
    public UUID getCustomerId() { return customerId; }
    public String getPurpose() { return purpose; }
    public String getTokenHash() { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getFailedAttempts() { return failedAttempts; }
    public Instant getConsumedAt() { return consumedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public boolean isConsumed() { return consumedAt != null; }
    public boolean isExpired()  { return Instant.now().isAfter(expiresAt); }

    /** Usable exactly once, before expiry, and only while under the attempt cap. */
    public boolean isUsable(int maxAttempts) {
        return !isConsumed() && !isExpired() && failedAttempts < maxAttempts;
    }

    public void recordFailure() { this.failedAttempts++; }
    public void consume()       { this.consumedAt = Instant.now(); }
}
