package com.fashion.commerce.shared.security;

import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;
import java.util.UUID;

/**
 * The authenticated customer, read from the bearer token.
 *
 * <p>Controllers take the id from here rather than from a path variable or a
 * request body. A customer id supplied by the caller is not an identity claim —
 * it is a request to act as someone, and accepting it is how one account reads
 * another's orders.
 */
public final class CurrentCustomer {

    private CurrentCustomer() {}

    public static Optional<UUID> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) return Optional.empty();
        if (!(authentication.getPrincipal() instanceof Jwt jwt)) return Optional.empty();

        // An allowlist, not a blocklist. Every principal is signed with the same
        // key, so anything not explicitly a shopper must be refused here — an
        // earlier version rejected only staff tokens, which meant a
        // client_credentials token resolved as a shopper whose id happened to be
        // the client's. Nothing leaked, because no customer has that id, but the
        // construction fails open: the next principal type added would inherit
        // the hole silently.
        //
        // Absent means customer, so tokens issued before the claim existed keep
        // working.
        String principalType = jwt.getClaimAsString("typ");
        if (principalType != null && !"customer".equals(principalType)) return Optional.empty();

        try {
            return Optional.of(UUID.fromString(jwt.getSubject()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();   // a malformed subject is not an identity
        }
    }

    public static UUID require() {
        return find().orElseThrow(() -> BusinessException.unauthorized(
            "auth.required", "Authentication is required"));
    }
}
