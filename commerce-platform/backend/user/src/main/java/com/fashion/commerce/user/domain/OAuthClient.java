package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

/** A client permitted to obtain tokens from the OAuth2 token endpoint. */
@Entity
@Table(name = "oauth_client")
public class OAuthClient extends BaseEntity {

    @Column(name = "client_id", nullable = false, length = 120)  private String clientId;
    @Column(name = "secret_hash", nullable = false)              private String secretHash;
    @Column(name = "display_name", nullable = false, length = 200) private String displayName;
    @Column(name = "grants", nullable = false, length = 200)      private String grants;
    @Column(name = "scopes", nullable = false, length = 200)      private String scopes;
    @Column(name = "status", nullable = false, length = 20)       private String status = "ACTIVE";
    @Column(name = "last_used_at")                                private Instant lastUsedAt;

    protected OAuthClient() {}

    public OAuthClient(String clientId, String secretHash, String displayName,
                       Set<String> grants, Set<String> scopes) {
        this.clientId = clientId;
        this.secretHash = secretHash;
        this.displayName = displayName;
        this.grants = String.join(" ", grants);
        this.scopes = String.join(" ", scopes);
    }

    public String getClientId() { return clientId; }
    public String getSecretHash() { return secretHash; }
    public String getDisplayName() { return displayName; }
    public boolean isActive() { return "ACTIVE".equals(status); }

    public Set<String> getGrants() { return split(grants); }
    public Set<String> getScopes() { return split(scopes); }

    /** Grants are per client: a browsing storefront must not be able to sign users in. */
    public boolean allows(String grantType) { return getGrants().contains(grantType); }

    public void recordUse(Instant at) { this.lastUsedAt = at; }

    private static Set<String> split(String value) {
        return value == null || value.isBlank() ? Set.of()
            : new LinkedHashSet<>(Arrays.asList(value.trim().split("\\s+")));
    }
}
