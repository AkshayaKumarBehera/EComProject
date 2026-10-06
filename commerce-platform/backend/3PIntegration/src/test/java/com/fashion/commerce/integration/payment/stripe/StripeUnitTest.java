package com.fashion.commerce.integration.payment.stripe;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

/**
 * The Stripe integration's pure functions — signature verification, which is
 * worth testing without a database or a network, and worth testing
 * separately from Razorpay's because the two schemes genuinely differ.
 */
class StripeUnitTest {

    @Nested
    @DisplayName("webhook signature verification")
    class Signatures {

        private final StripeSignatures signatures = new StripeSignatures();

        private String header(String timestamp, String signature) {
            return "t=" + timestamp + ",v1=" + signature;
        }

        @Test
        @DisplayName("a correctly signed, recent webhook verifies")
        void valid_webhook() {
            String body = "{\"type\":\"payment_intent.succeeded\",\"data\":{}}";
            long now = Instant.now().getEpochSecond();
            String signature = signatures.hmacHex(now + "." + body, "whsec_test");

            assertThat(signatures.isValidWebhook(body, header(String.valueOf(now), signature), "whsec_test"))
                .isTrue();
        }

        @Test
        @DisplayName("the signed payload is timestamp-dot-body, not the body alone")
        void payload_includes_timestamp() {
            // This is the actual difference from Razorpay's scheme: signing the
            // body alone would let a captured signature be replayed forever
            // against a different, still-plausible timestamp.
            String body = "{\"type\":\"payment_intent.succeeded\"}";
            long now = Instant.now().getEpochSecond();
            String bodyOnlySignature = signatures.hmacHex(body, "whsec_test");

            assertThat(signatures.isValidWebhook(body, header(String.valueOf(now), bodyOnlySignature),
                "whsec_test"))
                .as("a signature over the body alone must not verify against this scheme")
                .isFalse();
        }

        @Test
        @DisplayName("a tampered body does not verify")
        void tampered_body() {
            String signed = "{\"type\":\"payment_intent.succeeded\",\"amount\":100}";
            String tampered = "{\"type\":\"payment_intent.succeeded\",\"amount\":1}";
            long now = Instant.now().getEpochSecond();
            String signature = signatures.hmacHex(now + "." + signed, "whsec_test");

            assertThat(signatures.isValidWebhook(tampered, header(String.valueOf(now), signature),
                "whsec_test"))
                .isFalse();
        }

        @Test
        @DisplayName("the wrong secret does not verify")
        void wrong_secret() {
            String body = "{\"type\":\"payment_intent.succeeded\"}";
            long now = Instant.now().getEpochSecond();
            String signature = signatures.hmacHex(now + "." + body, "whsec_test");

            assertThat(signatures.isValidWebhook(body, header(String.valueOf(now), signature), "whsec_other"))
                .isFalse();
        }

        @Test
        @DisplayName("a signature older than the tolerance window is refused, even if genuine")
        void stale_timestamp_is_refused() {
            // Stripe's own replay defence: a captured, genuinely-signed delivery
            // must not verify indefinitely after the fact.
            String body = "{\"type\":\"payment_intent.succeeded\"}";
            Instant signedAt = Instant.now().minusSeconds(600); // 10 minutes old
            String signature = signatures.hmacHex(signedAt.getEpochSecond() + "." + body, "whsec_test");

            assertThat(signatures.isValidWebhook(body, header(String.valueOf(signedAt.getEpochSecond()), signature),
                "whsec_test", Instant.now()))
                .isFalse();
        }

        @Test
        @DisplayName("a missing header is a failure, not a pass")
        void missing_header() {
            assertThat(signatures.isValidWebhook("{}", null, "whsec_test")).isFalse();
        }

        @Test
        @DisplayName("a malformed header is a failure, not a pass")
        void malformed_header() {
            assertThat(signatures.isValidWebhook("{}", "not-a-valid-header", "whsec_test")).isFalse();
            assertThat(signatures.isValidWebhook("{}", "t=notanumber,v1=abc", "whsec_test")).isFalse();
        }

        @Test
        @DisplayName("an unconfigured secret fails loudly rather than obscurely")
        void empty_secret_is_diagnosable() {
            assertThatThrownBy(() -> signatures.hmacHex("{}", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("signing secret is required");
        }
    }
}
