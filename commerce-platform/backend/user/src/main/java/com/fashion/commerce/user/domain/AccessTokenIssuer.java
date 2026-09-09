package com.fashion.commerce.user.domain;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Mints the short-lived access JWT.
 *
 * <p>HMAC rather than RSA because this is a single deployable and the verifier
 * is the same process that signs. If a second service ever needs to verify these
 * independently, this becomes asymmetric with a published JWKS — that is a change
 * to this class alone, which is why signing lives behind it.
 *
 * <p>The token is deliberately short-lived. It cannot be revoked once issued, so
 * its validity window IS the revocation delay; the refresh token is where actual
 * withdrawal happens.
 */
@Component
public class AccessTokenIssuer {

    private final UserProperties properties;
    private final JWSSigner signer;

    public AccessTokenIssuer(UserProperties properties) {
        this.properties = properties;
        try {
            this.signer = new MACSigner(properties.jwtSecret().getBytes(StandardCharsets.UTF_8));
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot initialise the JWT signer", e);
        }
    }

    public String issue(UUID customerId) {
        return sign(customerId, "customer", null, java.util.Set.of(), java.util.Set.of());
    }

    /**
     * A staff token.
     *
     * <p>The {@code typ} claim is what stops these being interchangeable. Both
     * kinds are signed by the same key, so without it a staff token would satisfy
     * {@code CurrentCustomer} and be read as a shopper whose id happens to be the
     * operator's — and any endpoint guarded only by "authenticated" would accept
     * either. Roles ride along so authorization needs no database round trip on
     * every request.
     */
    public String issueForStaff(UUID staffUserId, String email, java.util.Set<String> roles) {
        return sign(staffUserId, "staff", email, roles, java.util.Set.of());
    }

    /**
     * A machine token for a registered OAuth2 client.
     *
     * <p>Carries no subject a person maps to — it identifies software, not a
     * shopper — so nothing that reads {@code CurrentCustomer} will ever resolve
     * it to an account. Scopes ride along as the {@code scope} claim, which is
     * where Spring Security's default converter looks.
     */
    public String issueForClient(UUID clientId, String clientName,
                                 java.util.Set<String> scopes) {
        return sign(clientId, "client", clientName, java.util.Set.of(), scopes);
    }

    /** A customer token that also carries scopes — the OAuth2 password grant. */
    public String issueForCustomer(UUID customerId, java.util.Set<String> scopes) {
        return sign(customerId, "customer", null, java.util.Set.of(), scopes);
    }

    private String sign(UUID subject, String principalType, String email,
                        java.util.Set<String> roles, java.util.Set<String> scopes) {
        Instant now = Instant.now();
        Instant expiry = now.plus(properties.accessTokenValidity());

        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
            .subject(subject.toString())
            .issuer(properties.jwtIssuer())
            .claim("typ", principalType)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(expiry))
            .jwtID(UUID.randomUUID().toString());

        // Carried so the audit trail can name the actor without a lookup on
        // every write — and so the trail still reads correctly for an operator
        // whose account is later deleted.
        if (email != null) builder.claim("email", email);
        if (!roles.isEmpty()) builder.claim("roles", java.util.List.copyOf(roles));
        // Space-delimited, which is what RFC 6749 specifies and what Spring
        // Security's default converter turns into SCOPE_ authorities.
        if (!scopes.isEmpty()) builder.claim("scope", String.join(" ", scopes));
        JWTClaimsSet claims = builder.build();

        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot sign the access token", e);
        }
        return jwt.serialize();
    }

    public long validitySeconds() { return properties.accessTokenValidity().toSeconds(); }
}
