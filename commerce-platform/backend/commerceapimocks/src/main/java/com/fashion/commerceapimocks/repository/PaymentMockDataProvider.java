package com.fashion.commerceapimocks.repository;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Razorpay- and Stripe-shaped bodies.
 *
 * <p>Transcribed from what {@code RazorpayGateway} and {@code StripeGateway}
 * actually parse — {@code id}, {@code amount}, {@code status},
 * {@code error.code} — not from the providers' full public schemas. A field the
 * adapter never reads is a field a mock does not need, and inventing one
 * invites it to be wrong.
 */
@Component
public class PaymentMockDataProvider implements MockDataProvider {

    @Override
    public String integration() { return "payment"; }

    // ------------------------------------------------------------ Razorpay

    /** Razorpay authorises in the customer's browser, so an order is "created", not captured. */
    public Map<String, Object> razorpayOrder(Map<String, Object> request) {
        Object receipt = request.get("receipt");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", deterministicId("order_MOCK", String.valueOf(receipt)));
        body.put("entity", "order");
        body.put("amount", request.getOrDefault("amount", 0));
        body.put("currency", request.getOrDefault("currency", "INR"));
        body.put("receipt", receipt);
        body.put("status", "created");
        body.put("attempts", 0);
        return body;
    }

    public Map<String, Object> razorpayCapture(String paymentId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", deterministicId("pay_MOCK", paymentId));
        body.put("entity", "payment");
        body.put("status", "captured");
        body.put("captured", true);
        return body;
    }

    public Map<String, Object> razorpayRefund(String paymentId, Map<String, Object> request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", deterministicId("rfnd_MOCK", paymentId));
        body.put("entity", "refund");
        body.put("payment_id", paymentId);
        body.put("amount", request.getOrDefault("amount", 0));
        body.put("status", "processed");
        return body;
    }

    /** Razorpay's own error envelope — what RazorpayGateway reads on a 4xx. */
    public Map<String, Object> razorpayError(String code, String description) {
        return Map.of("error", Map.of("code", code, "description", description, "source", "mock"));
    }

    // -------------------------------------------------------------- Stripe

    public Map<String, Object> stripePaymentIntent(String idempotencyKey, String amount,
                                                   String currency, String status) {
        String id = deterministicId("pi_MOCK", idempotencyKey);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", id);
        body.put("object", "payment_intent");
        body.put("amount", amount == null ? 0 : Long.parseLong(amount));
        body.put("currency", currency == null ? "inr" : currency);
        body.put("status", status);
        body.put("client_secret", id + "_secret_mock");
        return body;
    }

    public Map<String, Object> stripeRefund(String idempotencyKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", deterministicId("re_MOCK", idempotencyKey));
        body.put("object", "refund");
        body.put("status", "succeeded");
        return body;
    }

    /** Stripe's own error envelope — what StripeGateway reads on a 4xx. */
    public Map<String, Object> stripeError(String code, String message) {
        return Map.of("error", Map.of("type", "card_error", "code", code, "message", message));
    }
}
