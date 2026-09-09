package com.fashion.commerce.payment.domain;

import com.fashion.commerce.payment.api.GatewayRequest;
import com.fashion.commerce.payment.api.GatewayResult;
import com.fashion.commerce.payment.api.PaymentGateway;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * The multi-provider seam, tested without a Spring context or a network call.
 *
 * <p>This is the property the command-and-registry redesign exists to prove:
 * more than one gateway can be configured at once, and which one runs is
 * decided per call by name, not fixed for the whole application by which
 * single bean happened to win at startup.
 */
class PaymentGatewayRegistryTest {

    private static PaymentGateway named(String name) {
        return new PaymentGateway() {
            @Override public String name() { return name; }
            @Override public GatewayResult authorize(GatewayRequest r) { return GatewayResult.accepted(name); }
            @Override public GatewayResult capture(GatewayRequest r) { return GatewayResult.accepted(name); }
            @Override public GatewayResult refund(GatewayRequest r) { return GatewayResult.accepted(name); }
            @Override public GatewayResult voidAuthorization(GatewayRequest r) { return GatewayResult.accepted(name); }
        };
    }

    @Test
    @DisplayName("two gateways can be configured at once, resolved separately by name")
    void resolves_each_by_name() {
        var stripe = named("stripe");
        var razorpay = named("razorpay");
        var registry = new PaymentGatewayRegistry(List.of(stripe, razorpay));

        assertThat(registry.resolve("stripe")).isSameAs(stripe);
        assertThat(registry.resolve("razorpay")).isSameAs(razorpay);
    }

    @Test
    @DisplayName("resolution is case-insensitive, since merchant_account.gateway is free-typed config")
    void case_insensitive() {
        var registry = new PaymentGatewayRegistry(List.of(named("stripe")));

        assertThat(registry.resolve("STRIPE").name()).isEqualTo("stripe");
        assertThat(registry.resolve("Stripe").name()).isEqualTo("stripe");
    }

    @Test
    @DisplayName("an unconfigured gateway name fails clearly rather than resolving to whatever exists")
    void unknown_gateway_is_refused() {
        var registry = new PaymentGatewayRegistry(List.of(named("stub")));

        assertThatThrownBy(() -> registry.resolve("razorpay"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("razorpay");
    }

    @Test
    @DisplayName("three gateways coexist without any of them being chosen at startup")
    void supports_more_than_two() {
        var registry = new PaymentGatewayRegistry(List.of(named("stub"), named("razorpay"), named("stripe")));

        assertThat(registry.resolve("stub").name()).isEqualTo("stub");
        assertThat(registry.resolve("razorpay").name()).isEqualTo("razorpay");
        assertThat(registry.resolve("stripe").name()).isEqualTo("stripe");
    }
}
