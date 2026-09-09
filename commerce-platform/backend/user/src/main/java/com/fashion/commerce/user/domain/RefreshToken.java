package com.fashion.commerce.user.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A refresh token, rotated on every use.
 *
 * <p>Access tokens are stateless JWTs and cannot be withdrawn once issued, so
 * this table is where revocation actually lives. Every token belongs to a
 * <em>family</em> descended from one login: if an already-rotated token is
 * presented again, the family is revoked wholesale, because at that point the
 * legitimate holder and an attacker are indistinguishable and the only safe
 * outcome is that both must log in again.
 */
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Exactly one of these is set — the same exclusive arc price_row uses, and a
    // CHECK constraint enforces it. Rotation with replay detection is the most
    // security-sensitive code here, and a second copy of it for staff is how one
    // of the two quietly stops revoking families.
    @Column(name = "customer_id")    private UUID customerId;
    @Column(name = "staff_user_id")  private UUID staffUserId;
    @Column(name = "family_id",   nullable = false) private UUID familyId;
    @Column(name = "token_hash",  nullable = false, unique = true, length = 64) private String tokenHash;

    @Column(name = "issued_at",  nullable = false, updatable = false) private Instant issuedAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "rotated_at")                   private Instant rotatedAt;
    @Column(name = "revoked_at")                   private Instant revokedAt;
    @Column(name = "revoked_reason", length = 60)  private String revokedReason;

    @Column(name = "user_agent", length = 200) private String userAgent;
    @Column(name = "ip_address", length = 45)  private String ipAddress;

    protected RefreshToken() {}

    private RefreshToken(UUID familyId, String tokenHash, Instant expiresAt) {
        this.familyId = familyId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public static RefreshToken forCustomer(UUID customerId, UUID familyId,
                                           String tokenHash, Instant expiresAt) {
        RefreshToken token = new RefreshToken(familyId, tokenHash, expiresAt);
        token.customerId = customerId;
        return token;
    }

    public static RefreshToken forStaff(UUID staffUserId, UUID familyId,
                                        String tokenHash, Instant expiresAt) {
        RefreshToken token = new RefreshToken(familyId, tokenHash, expiresAt);
        token.staffUserId = staffUserId;
        return token;
    }

    @PrePersist void stamp() { if (issuedAt == null) issuedAt = Instant.now(); }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public UUID getStaffUserId() { return staffUserId; }
    public boolean isStaff() { return staffUserId != null; }
    public UUID getFamilyId() { return familyId; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRotatedAt() { return rotatedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public String getRevokedReason() { return revokedReason; }

    public boolean isRotated() { return rotatedAt != null; }
    public boolean isRevoked() { return revokedAt != null; }
    public boolean isExpired() { return Instant.now().isAfter(expiresAt); }
    public boolean isUsable() { return !isRotated() && !isRevoked() && !isExpired(); }

    public void markRotated() { this.rotatedAt = Instant.now(); }

    public void revoke(String reason) {
        if (this.revokedAt == null) {          // keep the first revocation's reason
            this.revokedAt = Instant.now();
            this.revokedReason = reason;
        }
    }

    public RefreshToken context(String userAgent, String ipAddress) {
        this.userAgent = userAgent;
        this.ipAddress = ipAddress;
        return this;
    }
}
