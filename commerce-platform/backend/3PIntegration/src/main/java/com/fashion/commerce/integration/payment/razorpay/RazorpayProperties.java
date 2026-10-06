package com.fashion.commerce.integration.payment.razorpay;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Razorpay credentials and endpoint.
 *
 * <p>Nothing here has a default that would work: the application refuses to
 * enable the adapter without real values, so a half-configured deployment fails
 * at startup rather than at a customer's checkout. Secrets come from the
 * environment or a secret manager and must never be committed — a leaked
 * key_secret allows refunds and payouts from the live account.
 */
@ConfigurationProperties(prefix = "commerce.payment.razorpay")
public record RazorpayProperties(boolean enabled, String keyId, String keySecret,
                                 String webhookSecret, String baseUrl,
                                 Duration connectTimeout, Duration readTimeout) {

    public RazorpayProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://api.razorpay.com/v1";
        // Defaults, not hardcoded policy: a deployment overrides either in
        // configuration without touching this class.
        if (connectTimeout == null) connectTimeout = Duration.ofSeconds(5);
        if (readTimeout == null) readTimeout = Duration.ofSeconds(20);
        if (enabled) {
            require(keyId, "commerce.payment.razorpay.key-id");
            require(keySecret, "commerce.payment.razorpay.key-secret");
            require(webhookSecret, "commerce.payment.razorpay.webhook-secret");
        }
    }

    /** Test keys are prefixed rzp_test_; live keys rzp_live_. */
    public boolean isTestMode() { return keyId != null && keyId.startsWith("rzp_test_"); }

    private static void require(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property
                + " must be set when Razorpay is enabled (supply it from the environment)");
        }
    }
}
