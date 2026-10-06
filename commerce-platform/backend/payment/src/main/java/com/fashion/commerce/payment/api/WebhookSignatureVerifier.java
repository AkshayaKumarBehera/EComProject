package com.fashion.commerce.payment.api;

/**
 * Proves a payment-provider callback came from that provider.
 *
 * <p>Payment owns what a callback <em>does</em> — landing it once, posting it
 * to the ledger. How a provider signs it, and the secret it is signed with, is
 * provider detail, implemented in the 3PIntegration module beside that
 * provider's gateway.
 */
public interface WebhookSignatureVerifier {

    /** {@code razorpay}, {@code stripe} — the webhook source this verifies. */
    String provider();

    /**
     * Whether a webhook secret is configured. Without one nothing can be
     * verified, and the endpoint must refuse rather than fall through.
     */
    boolean isConfigured();

    /** Whether {@code signatureHeader} is the provider's signature over {@code rawBody}. */
    boolean isValid(String rawBody, String signatureHeader);
}
