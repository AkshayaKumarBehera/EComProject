package com.fashion.commerce.store.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One domain bound to a {@link Website}. {@code website.domain} (V24) stays in
 * place as a denormalized "current primary domain" — every existing
 * uniqueness/activation check already reads it — while this table carries the
 * real one-to-many underneath it. The two are kept in sync by
 * {@code DefaultWebsiteDomainService.setPrimary}, in the same transaction.
 */
@Entity
@Table(name = "website_domain")
public class WebsiteDomain {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "website_id", nullable = false)
    private UUID websiteId;

    @Column(name = "domain", nullable = false, unique = true, length = 255)
    private String domain;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected WebsiteDomain() {}

    public WebsiteDomain(UUID websiteId, String domain) {
        this.websiteId = websiteId;
        this.domain = domain;
    }

    public UUID getId() { return id; }
    public UUID getWebsiteId() { return websiteId; }
    public String getDomain() { return domain; }
    public boolean isPrimary() { return primary; }
    public boolean isVerified() { return verified; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void makePrimary() { this.primary = true; }
    public void clearPrimary() { this.primary = false; }

    public void verify() {
        this.verified = true;
        this.verifiedAt = Instant.now();
    }
}
