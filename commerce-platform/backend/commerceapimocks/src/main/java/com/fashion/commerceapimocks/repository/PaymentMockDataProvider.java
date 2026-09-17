package com.fashion.commerceapimocks.repository;

import com.fashion.commerceapimocks.fixture.MockFixtureLoader;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Razorpay- and Stripe-shaped bodies.
 *
 * <p>The shapes live in {@code mock-data/payment/*.json} — transcribed from what
 * {@code RazorpayGateway} and {@code StripeGateway} actually parse, not from the
 * providers' full public schemas. This class only supplies what a static file
 * cannot: ids derived from the request, so the same call always produces the
 * same answer.
 */
@Component
public class PaymentMockDataProvider implements MockDataProvider {

    private static final long FIXTURE_CREATED_AT = 1_735_689_600L;

    private final MockFixtureLoader fixtures;

    PaymentMockDataProvider(MockFixtureLoader fixtures) { this.fixtures = fixtures; }

    @Override
    public String integration() { return "payment"; }

    // ------------------------------------------------------------ Razorpay

    /** Razorpay authorises in the customer's browser, so an order is "created", not captured. */
    public Map<String, Object> razorpayOrder(Map<String, Object> request) {
        Object receipt = request.get("receipt");
        return fixtures.load(integration(), "razorpay-order-success", Map.of(
            "orderId", deterministicId("order_MOCK", String.valueOf(receipt)),
            "amount", numberOr(request.get("amount"), 0),
            "currency", request.getOrDefault("currency", "INR"),
            "receipt", receipt == null ? "" : receipt,
            // Fixed so repeated calls are byte-for-byte assertable; the adapter
            // needs Razorpay's epoch-seconds shape, not a wall-clock value.
            "createdAt", FIXTURE_CREATED_AT));
    }

    public Map<String, Object> razorpayCapture(String paymentId, Map<String, Object> request) {
        return fixtures.load(integration(), "razorpay-capture-success", Map.of(
            "paymentId", deterministicId("pay_MOCK", paymentId),
            "amount", numberOr(request.get("amount"), 0),
            "currency", request.getOrDefault("currency", "INR")));
    }

    public Map<String, Object> razorpayRefund(String paymentId, Map<String, Object> request) {
        return fixtures.load(integration(), "razorpay-refund-success", Map.of(
            "refundId", deterministicId("rfnd_MOCK", paymentId),
            "paymentId", paymentId,
            "amount", numberOr(request.get("amount"), 0),
            "currency", request.getOrDefault("currency", "INR")));
    }

    /** Razorpay's own error envelope — what RazorpayGateway reads on a 4xx. */
    public Map<String, Object> razorpayError(String code, String description) {
        return fixtures.load(integration(), "razorpay-error",
            Map.of("code", code, "description", description));
    }

    // -------------------------------------------------------------- Stripe

    public Map<String, Object> stripePaymentIntent(String idempotencyKey, String amount,
                                                   String currency, String status) {
        return fixtures.load(integration(), "stripe-payment-intent-success", Map.of(
            "intentId", deterministicId("pi_MOCK", idempotencyKey),
            "amount", amount == null ? 0 : Long.parseLong(amount),
            "currency", currency == null ? "inr" : currency,
            "status", status));
    }

    public Map<String, Object> stripeRefund(String idempotencyKey) {
        return fixtures.load(integration(), "stripe-refund-success",
            Map.of("refundId", deterministicId("re_MOCK", idempotencyKey)));
    }

    /** Stripe's own error envelope — what StripeGateway reads on a 4xx. */
    public Map<String, Object> stripeError(String code, String message) {
        return fixtures.load(integration(), "stripe-error",
            Map.of("code", code, "message", message));
    }

    /**
     * Keeps a numeric field numeric in the rendered JSON. Substitution happens
     * on raw text, so a value that arrives as a string would produce
     * {@code "amount": 150000} only by luck — this makes it deliberate.
     */
    private static Object numberOr(Object value, long fallback) {
        if (value instanceof Number number) return number;
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
