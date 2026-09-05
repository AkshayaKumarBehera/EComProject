package com.fashion.commerce.user.domain;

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
    String jwtSecret,
    String jwtIssuer
) {
    public UserProperties {
        if (otpValidity == null)          otpValidity = Duration.ofMinutes(5);
        if (otpMaxAttempts <= 0)          otpMaxAttempts = 5;
        if (otpCooldown == null)          otpCooldown = Duration.ofMinutes(15);
        if (otpMaxPerCooldown <= 0)       otpMaxPerCooldown = 3;
        if (resetTokenValidity == null)   resetTokenValidity = Duration.ofMinutes(30);
        if (accessTokenValidity == null)  accessTokenValidity = Duration.ofMinutes(15);
        if (refreshTokenValidity == null) refreshTokenValidity = Duration.ofDays(30);
        if (jwtIssuer == null)            jwtIssuer = "commerce-platform";
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException(
                "commerce.user.jwt-secret must be set and at least 32 characters");
        }
    }
}
