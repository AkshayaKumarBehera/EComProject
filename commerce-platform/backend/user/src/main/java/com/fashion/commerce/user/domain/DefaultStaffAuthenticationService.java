package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.*;
import com.fashion.commerce.user.persistence.StaffUserRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultStaffAuthenticationService implements StaffAuthenticationService {

    private static final int MIN_PASSWORD_LENGTH = 12;

    /** Hashed once at class-load; matched against on every login with no real hash to compare, so timing does not reveal that. */
    private static final String DUMMY_PASSWORD_HASH =
        "$2a$10$ZZZZZZZZZZZZZZZZZZZZZuZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZ";

    private final StaffUserRepository staff;
    private final PasswordEncoder passwords;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final StaffAudit audit;
    private final LoginThrottle throttle;
    private final SecurityStateWriter securityState;

    DefaultStaffAuthenticationService(StaffUserRepository staff, PasswordEncoder passwords,
                                      AccessTokenIssuer accessTokens,
                                      RefreshTokenService refreshTokens, StaffAudit audit,
                                      LoginThrottle throttle, SecurityStateWriter securityState) {
        this.staff = staff;
        this.passwords = passwords;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
        this.throttle = throttle;
        this.securityState = securityState;
    }

    @Override
    @Transactional
    public AuthTokens login(String email, String password) {
        String identifier = email.trim().toLowerCase(Locale.ROOT);
        throttle.requireNotLockedOut(identifier, "STAFF");

        StaffUser user = staff.findByEmailIgnoreCase(email.trim())
            .orElse(null);

        // One message and one code whether the account is unknown, suspended or
        // the password is wrong. Distinguishing them turns this endpoint into a
        // way to enumerate who works here — and hashing a dummy value when there
        // is no real one to compare against keeps the timing the same too.
        boolean valid = user != null && user.isActive()
            && passwords.matches(password, user.getPasswordHash());
        if (!valid) {
            if (user == null || !user.isActive()) passwords.matches(password, DUMMY_PASSWORD_HASH);
            securityState.recordLoginFailure(identifier, "STAFF");
            throw BusinessException.unauthorized("auth.failed", "Sign-in failed");
        }

        user.recordLogin(Instant.now());
        return issue(user);
    }

    @Override
    @Transactional
    public AuthTokens refresh(String refreshToken) {
        var rotation = refreshTokens.rotate(refreshToken);
        if (!rotation.staff()) {
            // A shopper's refresh token presented on the staff endpoint. This is
            // the crossing that would matter, so it is refused explicitly rather
            // than failing later on a missing row.
            throw BusinessException.unauthorized("auth.failed", "Sign-in failed");
        }

        StaffUser user = staff.findById(rotation.principalId())
            .orElseThrow(() -> BusinessException.unauthorized("auth.failed", "Sign-in failed"));
        if (!user.isActive()) {
            // Suspending an operator has to end their session, not merely stop
            // the next login — otherwise a dismissal takes effect whenever the
            // access token happens to expire.
            refreshTokens.revokeAllForStaff(user.getId(), "ADMIN");
            throw BusinessException.unauthorized("auth.failed", "Sign-in failed");
        }

        return new AuthTokens(user.getId(),
            accessTokens.issueForStaff(user.getId(), user.getEmail(), user.getRoles()),
            accessTokens.validitySeconds(), rotation.refreshToken());
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken, "LOGOUT");
    }

    @Override
    @Transactional(readOnly = true)
    public StaffProfile profile(UUID staffUserId) {
        return view(staff.findById(staffUserId)
            .orElseThrow(() -> BusinessException.notFound("Staff", staffUserId)));
    }

    @Override
    @Transactional
    public StaffProfile create(String email, String password, String firstName,
                               String lastName, Set<String> roles) {
        String normalised = email.trim().toLowerCase();
        if (staff.existsByEmailIgnoreCase(normalised)) {
            throw BusinessException.conflict("staff.exists",
                "An operator with that email already exists");
        }
        checkPassword(password);
        checkRoles(roles);

        StaffUser user = new StaffUser(normalised, passwords.encode(password), firstName, lastName);
        roles.forEach(user::grant);
        StaffUser saved = staff.save(user);

        audit.record("STAFF_CREATED", "STAFF", saved.getId().toString(),
            java.util.Map.of("email", normalised, "roles", roles));
        return view(saved);
    }

    @Override
    @Transactional
    public void setRoles(UUID staffUserId, Set<String> roles) {
        checkRoles(roles);
        StaffUser user = staff.findById(staffUserId)
            .orElseThrow(() -> BusinessException.notFound("Staff", staffUserId));

        Set<String> before = Set.copyOf(user.getRoles());
        before.forEach(user::revoke);
        roles.forEach(user::grant);

        // Access tokens already issued still carry the old roles until they
        // expire, so a removed permission lingers for the token's lifetime.
        // Ending the sessions makes the change take effect now.
        refreshTokens.revokeAllForStaff(staffUserId, "ADMIN");

        audit.record("STAFF_ROLES_CHANGED", "STAFF", staffUserId.toString(),
            java.util.Map.of("from", before, "to", roles));
    }

    @Override
    @Transactional
    public void suspend(UUID staffUserId) {
        StaffUser user = staff.findById(staffUserId)
            .orElseThrow(() -> BusinessException.notFound("Staff", staffUserId));
        user.suspend();
        refreshTokens.revokeAllForStaff(staffUserId, "ADMIN");

        audit.record("STAFF_SUSPENDED", "STAFF", staffUserId.toString(),
            java.util.Map.of("email", user.getEmail()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffProfile> listAll() {
        return staff.findAll().stream().map(this::view).toList();
    }

    // ------------------------------------------------------------------ detail

    private AuthTokens issue(StaffUser user) {
        return new AuthTokens(user.getId(),
            accessTokens.issueForStaff(user.getId(), user.getEmail(), user.getRoles()),
            accessTokens.validitySeconds(),
            refreshTokens.issueNewStaffFamily(user.getId()));
    }

    private void checkPassword(String password) {
        // Length over composition rules: a staff account can change every price
        // in the catalogue, and character-class requirements demonstrably push
        // people toward predictable substitutions rather than longer secrets.
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw BusinessException.unprocessable("staff.weak_password",
                "A staff password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }

    private void checkRoles(Set<String> roles) {
        if (roles == null || roles.isEmpty()) {
            // An operator with no roles can sign in and do nothing, which looks
            // like a broken console rather than a permissions problem.
            throw BusinessException.unprocessable("staff.no_roles",
                "An operator must have at least one role");
        }
        roles.stream().filter(r -> !StaffRoles.ALL.contains(r)).findFirst().ifPresent(unknown -> {
            throw BusinessException.unprocessable("staff.unknown_role", "Unknown role " + unknown);
        });
    }

    private StaffProfile view(StaffUser user) {
        return new StaffProfile(user.getId(), user.getEmail(), user.displayName(),
            user.getStatus(), user.getRoles());
    }
}
