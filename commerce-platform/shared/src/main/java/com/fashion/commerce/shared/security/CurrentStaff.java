package com.fashion.commerce.shared.security;

import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.*;

/**
 * The authenticated back-office operator, read from the bearer token.
 *
 * <p>Requires {@code typ=staff}. Both principals are signed with the same key,
 * so without that check a shopper's token would resolve here as an operator with
 * no roles — which authorization would then refuse, but only by accident. The
 * type is checked explicitly so the refusal is by design.
 */
public final class CurrentStaff {

    /** Identity plus roles, as the token asserts them. */
    public record Principal(UUID id, String email, Set<String> roles) {
        public boolean hasRole(String role) { return roles.contains(role); }
    }

    private CurrentStaff() {}

    public static Optional<Principal> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) return Optional.empty();
        if (!(authentication.getPrincipal() instanceof Jwt jwt)) return Optional.empty();
        if (!"staff".equals(jwt.getClaimAsString("typ"))) return Optional.empty();

        try {
            List<String> roles = jwt.getClaimAsStringList("roles");
            return Optional.of(new Principal(
                UUID.fromString(jwt.getSubject()),
                Optional.ofNullable(jwt.getClaimAsString("email")).orElse("unknown"),
                roles == null ? Set.of() : Set.copyOf(roles)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();   // a malformed subject is not an identity
        }
    }

    public static Principal require() {
        return find().orElseThrow(() -> BusinessException.unauthorized(
            "auth.staff_required", "Staff authentication is required"));
    }
}
