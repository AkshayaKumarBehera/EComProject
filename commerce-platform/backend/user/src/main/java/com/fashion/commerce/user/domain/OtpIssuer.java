package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.persistence.VerificationTokenRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Issues and verifies one-time codes for every purpose that needs one.
 *
 * <p>Centralised because the security properties — cooldown, expiry, attempt
 * cap, single use — must be identical whether the code is for login,
 * registration or a password reset. Reimplementing them per flow is how one
 * flow ends up with no attempt cap.
 */
@Service
public class OtpIssuer {

    private final VerificationTokenRepository tokens;
    private final OneTimeCodes codes;
    private final UserProperties properties;
    private final OutboxWriter outbox;
    private final SecurityStateWriter securityState;

    OtpIssuer(VerificationTokenRepository tokens, OneTimeCodes codes,
              UserProperties properties, OutboxWriter outbox,
              SecurityStateWriter securityState) {
        this.securityState = securityState;
        this.tokens = tokens;
        this.codes = codes;
        this.properties = properties;
        this.outbox = outbox;
    }

    /**
     * Creates a code and queues its delivery.
     *
     * <p>Delivery goes through the outbox rather than an inline SMS call: the
     * code must not exist in the database unless the transaction commits, and the
     * customer must not receive a code for a registration that rolled back.
     */
    @Transactional
    public void issue(String identifier, String purpose, UUID customerId, String channel) {
        enforceCooldown(identifier, purpose);

        String otp = codes.newOtp();
        tokens.save(new VerificationToken(identifier, customerId, purpose,
            codes.hashOtp(otp), Instant.now().plus(properties.otpValidity())));

        outbox.publish("VERIFICATION", customerId == null ? UUID.randomUUID() : customerId,
            "OtpRequested", Map.of(
                "identifier", identifier,
                "purpose", purpose,
                "channel", channel,
                "code", otp,               // the only place it leaves this service
                "expiresInSeconds", properties.otpValidity().toSeconds()));
    }

    /**
     * Verifies and consumes a code.
     *
     * <p>Only the newest outstanding code for an identifier is honoured. Allowing
     * any unexpired code to work would multiply the attacker's chances with every
     * resend the customer requests.
     */
    @Transactional
    public VerificationToken verify(String identifier, String purpose, String submitted) {
        VerificationToken token = tokens
            .findByIdentifierAndPurposeOrderByCreatedAtDesc(identifier, purpose)
            .stream().findFirst()
            .orElseThrow(() -> BusinessException.unauthorized("otp.invalid",
                "The code is not valid"));

        if (!token.isUsable(properties.otpMaxAttempts())) {
            throw BusinessException.unauthorized("otp.invalid", "The code is not valid");
        }
        if (!codes.otpMatches(submitted, token.getTokenHash())) {
            // Committed in its own transaction: this method throws, and an inline
            // increment would roll back with it — leaving the cap counting nothing.
            securityState.recordOtpFailure(token.getId());
            throw BusinessException.unauthorized("otp.invalid", "The code is not valid");
        }

        token.consume();
        return token;
    }

    private void enforceCooldown(String identifier, String purpose) {
        Instant since = Instant.now().minus(properties.otpCooldown());
        long recent = tokens.countByIdentifierAndPurposeAndCreatedAtAfter(identifier, purpose, since);
        if (recent >= properties.otpMaxPerCooldown()) {
            // Rate limiting is a cost control as much as a security one: every SMS
            // is billed, and an unthrottled endpoint is a way to spend real money.
            throw BusinessException.tooManyRequests("otp.too_many_requests",
                "Too many codes requested. Please wait before trying again.");
        }
    }
}
