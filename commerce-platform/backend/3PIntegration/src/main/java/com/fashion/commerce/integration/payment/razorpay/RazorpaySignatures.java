package com.fashion.commerce.integration.payment.razorpay;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * HMAC-SHA256 verification for Razorpay's two distinct signatures.
 *
 * <p>They are not the same signature and use different secrets, which is easy to
 * conflate:
 * <ul>
 *   <li><b>Webhook</b> — HMAC of the <em>raw request body</em>, keyed by the
 *       webhook secret, sent in {@code X-Razorpay-Signature}.</li>
 *   <li><b>Checkout callback</b> — HMAC of {@code order_id|payment_id}, keyed by
 *       the API key secret, returned to the browser after payment.</li>
 * </ul>
 *
 * <p>The webhook body must be hashed exactly as received. Deserialising and
 * re-serialising it changes whitespace and key order, and the signature then
 * never matches — which usually gets "fixed" by disabling verification.
 */
@Component
public class RazorpaySignatures {

    /** @param rawBody the request body exactly as received, not re-serialised */
    public boolean isValidWebhook(String rawBody, String providedSignature, String webhookSecret) {
        return matches(hmacHex(rawBody, webhookSecret), providedSignature);
    }

    public boolean isValidCheckout(String razorpayOrderId, String razorpayPaymentId,
                                   String providedSignature, String keySecret) {
        return matches(hmacHex(razorpayOrderId + "|" + razorpayPaymentId, keySecret),
            providedSignature);
    }

    String hmacHex(String payload, String secret) {
        // An empty key makes SecretKeySpec throw IllegalArgumentException("Empty
        // key"), which surfaced as a baffling 422 on the webhook endpoint before
        // callers started checking. Failing here with the actual reason is kinder.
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
        if (provided == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8));
    }
}
