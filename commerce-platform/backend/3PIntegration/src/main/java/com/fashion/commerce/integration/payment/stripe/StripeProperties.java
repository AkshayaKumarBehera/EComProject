package com.fashion.commerce.integration.payment.stripe;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Stripe credentials and endpoint.
 *
 * <p>Nothing here has a default that would work: the application refuses to
 * enable the adapter without real values, so a half-configured deployment fails
 * at startup rather than at a customer's checkout. Secrets come from the
 * environment or a secret manager and must never be committed — a leaked
 * secret key allows charges and refunds against the live account.
 */
@ConfigurationProperties(prefix = "commerce.payment.stripe")
public record StripeProperties(boolean enabled, String secretKey, String publishableKey,
                               String webhookSecret, String baseUrl,
                               Duration connectTimeout, Duration readTimeout) {

    public StripeProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://api.stripe.com/v1";
        if (connectTimeout == null) connectTimeout = Duration.ofSeconds(5);
        if (readTimeout == null) readTimeout = Duration.ofSeconds(20);
        if (enabled) {
            require(secretKey, "commerce.payment.stripe.secret-key");
            require(publishableKey, "commerce.payment.stripe.publishable-key");
            require(webhookSecret, "commerce.payment.stripe.webhook-secret");
        }
    }

    /** Test keys are prefixed sk_test_; live keys sk_live_. */
    public boolean isTestMode() { return secretKey != null && secretKey.startsWith("sk_test_"); }

    private static void require(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property
                + " must be set when Stripe is enabled (supply it from the environment)");
        }
    }
}
