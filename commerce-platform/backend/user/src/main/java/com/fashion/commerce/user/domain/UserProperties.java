package com.fashion.commerce.user.domain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Security parameters, configurable because they are policy rather than logic.
 *
 * <p>Defaults chosen for an Indian storefront: a five-minute OTP is long enough
 * to survive SMS delivery latency without leaving a usable code lying around,
 * and five attempts is generous for mistyping while still making a 10^6
 * search space impractical.
 */
@ConfigurationProperties(prefix = "commerce.user")
public record UserProperties(
    Duration otpValidity,
    int otpMaxAttempts,
    Duration otpCooldown,
    int otpMaxPerCooldown,
    Duration resetTokenValidity,
    Duration accessTokenValidity,
    Duration refreshTokenValidity,
    int loginMaxAttempts,
    Duration loginCooldown,
    String jwtSecret,
    String jwtIssuer
) {
    /**
     * The value shipped in application.yml's own default, so a fresh clone
     * starts with no setup. Long enough (and random-looking enough) to pass
     * the length check below on its own — length alone would let this exact
     * string run in a real deployment forever if an operator forgot to set
     * {@code COMMERCE_JWT_SECRET}. It is checked into the repository, so
     * anyone can forge a token — including one claiming the ADMIN role —
     * against any deployment still running it.
     *
     * <p>Logged loudly here rather than refused, so a fresh clone still runs with
     * zero setup (see the media base-url default). This class cannot see which
     * environment it is in; {@code UserSecurityConfig} can, and refuses to boot
     * a production or staging deployment that is still using it.
     */
    public static final String DEV_DEFAULT_JWT_SECRET =
        "dev-only-secret-do-not-use-in-production-32ch";

    private static final Logger log = LoggerFactory.getLogger(UserProperties.class);

    public UserProperties {
        if (otpValidity == null)          otpValidity = Duration.ofMinutes(5);
        if (otpMaxAttempts <= 0)          otpMaxAttempts = 5;
        if (otpCooldown == null)          otpCooldown = Duration.ofMinutes(15);
        if (otpMaxPerCooldown <= 0)       otpMaxPerCooldown = 3;
        if (resetTokenValidity == null)   resetTokenValidity = Duration.ofMinutes(30);
        if (accessTokenValidity == null)  accessTokenValidity = Duration.ofMinutes(15);
        if (refreshTokenValidity == null) refreshTokenValidity = Duration.ofDays(30);
        // Five wrong passwords in fifteen minutes is generous for a fumbled
        // login and still makes an online guessing attack impractical against
        // a password with any real entropy — the same balance OTP's own
        // attempt cap strikes against a six-digit code.
        if (loginMaxAttempts <= 0)        loginMaxAttempts = 5;
        if (loginCooldown == null)        loginCooldown = Duration.ofMinutes(15);
        if (jwtIssuer == null)            jwtIssuer = "commerce-platform";
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException(
                "commerce.user.jwt-secret must be set and at least 32 characters");
        }
        if (jwtSecret.equals(DEV_DEFAULT_JWT_SECRET)) {
            log.warn("""
                ****************************************************************
                SECURITY WARNING: commerce.user.jwt-secret is still the checked-in
                development default. Anyone with a copy of this repository can
                forge a valid access token for any account, including ADMIN, on
                any deployment still running it. Set COMMERCE_JWT_SECRET to a
                real, private value before this is reachable from outside your
                own machine.
                ****************************************************************
                """);
        }
    }

    /** True while the signing key is still the value checked into application.yml. */
    public boolean usesDevelopmentDefaultSecret() {
        return DEV_DEFAULT_JWT_SECRET.equals(jwtSecret);
    }
}
