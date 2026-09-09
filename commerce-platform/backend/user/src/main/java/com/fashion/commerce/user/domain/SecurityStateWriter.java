package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.persistence.LoginFailureRepository;
import com.fashion.commerce.user.persistence.RefreshTokenRepository;
import com.fashion.commerce.user.persistence.VerificationTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Security state that must survive the failure that caused it.
 *
 * <p>Every write here runs in its own transaction, and that is the entire point.
 * Recording a failed OTP guess, or revoking a token family after detecting
 * replay, happens on a path that then throws — and a thrown exception rolls the
 * caller's transaction back. Written inline, the attempt counter would reset on
 * every wrong guess and the cap would count nothing, leaving a six-digit code
 * open to unlimited enumeration.
 *
 * <p>This is the exact opposite of the invoice-number counter, which must roll
 * back with its order. Same mechanism, opposite requirement — so both are stated
 * explicitly rather than left to the default.
 *
 * <p>A separate bean because {@code REQUIRES_NEW} is applied by the proxy: a
 * self-invocation inside the calling service would silently join the outer
 * transaction and reintroduce the bug.
 */
@Service
public class SecurityStateWriter {

    private final VerificationTokenRepository verificationTokens;
    private final RefreshTokenRepository refreshTokens;
    private final LoginFailureRepository loginFailures;

    SecurityStateWriter(VerificationTokenRepository verificationTokens,
                        RefreshTokenRepository refreshTokens,
                        LoginFailureRepository loginFailures) {
        this.verificationTokens = verificationTokens;
        this.refreshTokens = refreshTokens;
        this.loginFailures = loginFailures;
    }

    /** Commits immediately, so a wrong guess is counted even though the login fails. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordOtpFailure(UUID tokenId) {
        verificationTokens.incrementFailedAttempts(tokenId);
    }

    /** Commits immediately, so replay revocation is not undone by the rejection. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeFamily(UUID familyId, String reason) {
        refreshTokens.revokeFamily(familyId, reason, Instant.now());
    }

    /**
     * Commits immediately, so a wrong password is counted even though the
     * login it belongs to throws. See {@code LoginThrottle} for the read side.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginFailure(String identifier, String principal) {
        loginFailures.save(new LoginFailure(identifier, principal));
    }
}
