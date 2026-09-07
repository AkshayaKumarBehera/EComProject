package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.user.persistence.LoginFailureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * The read side of login brute-force protection — see the V21 migration and
 * {@link SecurityStateWriter#recordLoginFailure} for the write side and why
 * it lives in its own transaction.
 *
 * <p>Counts recent failures rather than tracking a lockout flag: a flag would
 * need its own reset rule, and "N failures in the last M minutes" already
 * self-heals the moment the window passes, the same property {@code
 * OtpIssuer}'s own cooldown relies on.
 */
@Service
public class LoginThrottle {

    private final LoginFailureRepository failures;
    private final UserProperties properties;

    LoginThrottle(LoginFailureRepository failures, UserProperties properties) {
        this.failures = failures;
        this.properties = properties;
    }

    /**
     * @throws BusinessException (429) if this identifier has failed too many
     *         times recently. Call before touching the password hash — a
     *         locked-out guess should not cost a bcrypt comparison either.
     */
    @Transactional(readOnly = true)
    public void requireNotLockedOut(String identifier, String principal) {
        Instant since = Instant.now().minus(properties.loginCooldown());
        long recent = failures.countByIdentifierAndPrincipalAndCreatedAtAfter(identifier, principal, since);
        if (recent >= properties.loginMaxAttempts()) {
            throw BusinessException.tooManyRequests("auth.too_many_attempts",
                "Too many failed sign-in attempts. Please wait before trying again.");
        }
    }
}
