package com.fashion.commerce.integration.payment.stripe;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

/**
 * HMAC-SHA256 verification for Stripe's webhook signature — a different
 * scheme from Razorpay's, and left different rather than forced to match.
 *
 * <p>The {@code Stripe-Signature} header carries a timestamp alongside the
 * signature ({@code t=1614556800,v1=5257a86...}), and the signed payload is
 * {@code "{timestamp}.{raw body}"}, not the body alone. Razorpay signs only
 * the body; Stripe's inclusion of the timestamp is what lets it also reject a
 * replayed-but-genuine signature outside a tolerance window, which a
 * body-only scheme cannot do at all. Trying to squeeze both providers through
 * one signature method is exactly the kind of false generalisation the
 * per-adapter shape here avoids.
 */
@Component
class StripeSignatures {

    /** Stripe's own recommended tolerance for how old a signed timestamp may be. */
    private static final long TOLERANCE_SECONDS = 300;

    /** @param rawBody the request body exactly as received, not re-serialised */
    boolean isValidWebhook(String rawBody, String stripeSignatureHeader, String webhookSecret) {
        return isValidWebhook(rawBody, stripeSignatureHeader, webhookSecret, Instant.now());
    }

    /** Overload with an explicit clock, so the tolerance window is actually testable. */
    boolean isValidWebhook(String rawBody, String stripeSignatureHeader, String webhookSecret, Instant now) {
        if (stripeSignatureHeader == null || stripeSignatureHeader.isBlank()) return false;

        String timestamp = null;
        String signature = null;
        for (String element : stripeSignatureHeader.split(",")) {
            String[] pair = element.split("=", 2);
            if (pair.length != 2) continue;
            if ("t".equals(pair[0])) timestamp = pair[1];
            else if ("v1".equals(pair[0])) signature = pair[1];
        }
        if (timestamp == null || signature == null) return false;

        long signedAt;
        try {
            signedAt = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(now.getEpochSecond() - signedAt) > TOLERANCE_SECONDS) return false;

        String expected = hmacHex(timestamp + "." + rawBody, webhookSecret);
        return matches(expected, signature);
    }

    String hmacHex(String payload, String secret) {
        // An empty key makes SecretKeySpec throw IllegalArgumentException("Empty
        // key"), which would otherwise surface as a baffling 422 on the webhook
        // endpoint. Failing here with the actual reason is kinder.
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("A signing secret is required but none is configured");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is required and must be available", e);
        }
    }

    /**
     * Constant-time comparison. A byte-by-byte equals leaks how much of the
     * signature matched through timing, which is enough to forge one given
     * patience — and a webhook endpoint can be probed indefinitely.
     */
    private static boolean matches(String expected, String provided) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8));
    }
}
