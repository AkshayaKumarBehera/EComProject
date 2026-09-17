package com.fashion.commerceapimocks.fixture;

import com.fashion.commerceapimocks.exception.MockConfigurationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The fixture layer: JSON owns the response shape, Java owns only what has to
 * be derived from the request.
 */
class MockFixtureLoaderTest {

    private MockFixtureLoader loader() {
        return new MockFixtureLoader(new ObjectMapper());
    }

    @Test
    @DisplayName("a shipped fixture renders with its derived values substituted")
    void loads_from_the_classpath() {
        Map<String, Object> body = loader().load("logistics", "shipment-success",
            Map.of("shipmentId", "3PL-123", "awb", "AWB-XYZ"));

        assertThat(body).containsEntry("status", "ACCEPTED")
            .containsEntry("shipmentId", "3PL-123")
            .containsEntry("awb", "AWB-XYZ")
            .containsEntry("carrier", "SimuEx Logistics");
    }

    @Test
    @DisplayName("a numeric placeholder stays a JSON number, not a string")
    void numbers_stay_numbers() {
        // Substitution runs on raw text before parsing, so "amount": {{amount}}
        // has to yield 150000 and not "150000" — an adapter reading a long would
        // fail on the latter.
        Map<String, Object> body = loader().load("payment", "razorpay-order-success", Map.of(
            "orderId", "order_MOCK-1", "amount", 150000, "currency", "INR",
            "receipt", "R-1", "createdAt", 1735689600L));

        assertThat(body.get("amount")).isInstanceOf(Number.class).isEqualTo(150000);
        assertThat(body.get("orderId")).isNull();          // not a field Razorpay sends
        assertThat(body.get("id")).isEqualTo("order_MOCK-1");
    }

    @Test
    @DisplayName("string placeholders are JSON-escaped before parsing")
    void strings_are_escaped() {
        Map<String, Object> body = loader().load("payment", "razorpay-order-success", Map.of(
            "orderId", "order_MOCK-1", "amount", 150000, "currency", "INR",
            "receipt", "order-\"one\"\nsecond-line", "createdAt", 1735689600L));

        assertThat(body.get("receipt")).isEqualTo("order-\"one\"\nsecond-line");
    }

    @Test
    @DisplayName("a placeholder nobody supplied fails loudly rather than shipping {{...}} to the caller")
    void unresolved_placeholder_is_refused() {
        // The worst outcome would be a body that parses but silently does not
        // match the contract, because the caller reads it as the real answer.
        assertThatThrownBy(() -> loader().load("logistics", "shipment-success",
                Map.of("shipmentId", "3PL-123")))
            .isInstanceOf(MockConfigurationException.class)
            .hasMessageContaining("{{awb}}");
    }

    @Test
    @DisplayName("a missing fixture names the path it expected")
    void missing_fixture_is_refused() {
        assertThatThrownBy(() -> loader().load("payment", "does-not-exist", Map.of()))
            .isInstanceOf(MockConfigurationException.class)
            .hasMessageContaining("mock-data/payment/does-not-exist.json");
    }

    @Test
    @DisplayName("path traversal is refused before a classpath resource is read")
    void path_traversal_is_refused() {
        assertThatThrownBy(() -> loader().load("../payment", "razorpay-order-success", Map.of()))
            .isInstanceOf(MockConfigurationException.class)
            .hasMessageContaining("lowercase letters, digits, and hyphens");
    }

    @Test
    @DisplayName("every shipped fixture is valid JSON with its placeholders declared")
    void shipped_fixtures_are_wellformed() {
        // Cheap guard against a fixture edited into invalid JSON: a broken one
        // would otherwise surface as a 500 from an integration nobody changed.
        var loader = loader();
        assertThat(loader.load("logistics", "shipment-rejected",
            Map.of("reasonCode", "c", "reason", "r"))).isNotEmpty();
        assertThat(loader.load("vendor", "order-acknowledged",
            Map.of("vendorOrderId", "V-1", "acknowledgedAt", "now"))).isNotEmpty();
        assertThat(loader.load("vendor", "order-labelled",
            Map.of("vendorOrderId", "V-1", "acknowledgedAt", "now", "trackingId", "T-1"))).isNotEmpty();
        assertThat(loader.load("notification", "message-queued",
            Map.of("messageId", "m", "channel", "EMAIL", "acceptedAt", "now"))).isNotEmpty();
        assertThat(loader.load("payment", "razorpay-error",
            Map.of("code", "c", "description", "d"))).isNotEmpty();
        assertThat(loader.load("payment", "stripe-error",
            Map.of("code", "c", "message", "m"))).isNotEmpty();
        assertThat(loader.load("payment", "stripe-payment-intent-success",
            Map.of("intentId", "pi_1", "amount", 100, "currency", "inr", "status", "succeeded")))
            .isNotEmpty();
        assertThat(loader.load("payment", "stripe-refund-success",
            Map.of("refundId", "re_1"))).isNotEmpty();
        assertThat(loader.load("payment", "razorpay-capture-success",
            Map.of("paymentId", "pay_1", "amount", 100, "currency", "INR"))).isNotEmpty();
        assertThat(loader.load("payment", "razorpay-refund-success",
            Map.of("refundId", "r_1", "paymentId", "p_1", "amount", 100, "currency", "INR")))
            .isNotEmpty();
        assertThat(loader.load("logistics", "shipment-prepared",
            Map.of("shipmentId", "s", "stagedAt", "now"))).isNotEmpty();
    }
}
