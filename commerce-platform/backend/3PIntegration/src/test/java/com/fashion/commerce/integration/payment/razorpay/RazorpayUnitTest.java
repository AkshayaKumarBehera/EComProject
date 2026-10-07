package com.fashion.commerce.integration.payment.razorpay;

import com.fashion.commerce.payment.api.Paise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;

/**
 * The two pieces of Razorpay integration that are pure functions, and are
 * therefore worth testing without a database or a network.
 */
class RazorpayUnitTest {

    @Nested
    @DisplayName("rupees to paise")
    class PaiseConversion {

        @Test
        @DisplayName("whole rupees become paise, not rupees")
        void whole_rupees() {
            // The factor-of-100 error fails expensively: ₹1,500 charged as ₹150,000.
            assertThat(Paise.fromRupees(new BigDecimal("1500.00"))).isEqualTo(150_000L);
            assertThat(Paise.fromRupees(new BigDecimal("1"))).isEqualTo(100L);
        }

        @Test
        @DisplayName("paise are preserved exactly")
        void with_paise() {
            assertThat(Paise.fromRupees(new BigDecimal("1500.13"))).isEqualTo(150_013L);
            assertThat(Paise.fromRupees(new BigDecimal("0.01"))).isEqualTo(1L);
        }

        @Test
        @DisplayName("sub-paise precision is refused rather than rounded away")
        void sub_paise_is_rejected() {
            // Rounding here would hide a defect in whatever produced the amount.
            assertThatThrownBy(() -> Paise.fromRupees(new BigDecimal("10.005")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sub-paise");
        }

        @Test
        @DisplayName("the conversion round-trips")
        void round_trip() {
            assertThat(Paise.toRupees(150_013L)).isEqualByComparingTo("1500.13");
            assertThat(Paise.toRupees(Paise.fromRupees(new BigDecimal("2499.99"))))
                .isEqualByComparingTo("2499.99");
        }
    }

    @Nested
    @DisplayName("signature verification")
    class Signatures {

        private final RazorpaySignatures signatures = new RazorpaySignatures();

        @Test
        @DisplayName("a correctly signed webhook body verifies")
        void valid_webhook() {
            String body = "{\"event\":\"payment.captured\",\"payload\":{}}";
            String expected = signatures.hmacHex(body, "whsec-test");

            assertThat(signatures.isValidWebhook(body, expected, "whsec-test")).isTrue();
        }

        @Test
        @DisplayName("a tampered body does not verify")
        void tampered_body() {
            String body = "{\"event\":\"payment.captured\",\"amount\":100}";
            String signature = signatures.hmacHex(body, "whsec-test");
            String tampered = "{\"event\":\"payment.captured\",\"amount\":1}";

            assertThat(signatures.isValidWebhook(tampered, signature, "whsec-test")).isFalse();
        }

        @Test
        @DisplayName("the wrong secret does not verify")
        void wrong_secret() {
            String body = "{\"event\":\"payment.captured\"}";
            String signature = signatures.hmacHex(body, "whsec-test");

            assertThat(signatures.isValidWebhook(body, signature, "whsec-other")).isFalse();
        }

        @Test
        @DisplayName("a missing signature is a failure, not a pass")
        void missing_signature() {
            // A null header must never fall through to "no signature, no problem".
            assertThat(signatures.isValidWebhook("{}", null, "whsec-test")).isFalse();
        }

        @Test
        @DisplayName("whitespace matters: the raw body must be hashed as received")
        void raw_body_is_significant() {
            String asReceived = "{\"event\":\"payment.captured\"}";
            String reserialised = "{ \"event\" : \"payment.captured\" }";
            String signature = signatures.hmacHex(asReceived, "whsec-test");

            assertThat(signatures.isValidWebhook(reserialised, signature, "whsec-test"))
                .as("this is why the controller takes a raw String, not a DTO")
                .isFalse();
        }

        @Test
        @DisplayName("an unconfigured secret fails loudly rather than obscurely")
        void empty_secret_is_diagnosable() {
            // SecretKeySpec throws IllegalArgumentException("Empty key") for a blank
            // secret, which reached the webhook endpoint as a baffling 422. The
            // message must say what is actually wrong.
            assertThatThrownBy(() -> signatures.hmacHex("{}", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("signing secret is required");

            assertThatThrownBy(() -> signatures.hmacHex("{}", null))
                .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("the checkout callback signature is over order|payment with the key secret")
        void checkout_signature() {
            String expected = signatures.hmacHex("order_ABC|pay_XYZ", "keysecret");

            assertThat(signatures.isValidCheckout("order_ABC", "pay_XYZ", expected, "keysecret"))
                .isTrue();
            assertThat(signatures.isValidCheckout("order_ABC", "pay_OTHER", expected, "keysecret"))
                .as("a different payment id must not verify against the same signature")
                .isFalse();
        }
    }
}
