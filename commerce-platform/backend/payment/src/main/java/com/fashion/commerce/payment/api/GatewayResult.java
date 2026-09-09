package com.fashion.commerce.payment.api;

import java.util.Map;

/**
 * What a provider said.
 *
 * <p>{@code REVIEW} is a distinct outcome rather than a flavour of accept or
 * decline, and Razorpay is exactly why. Its authorisation happens in the
 * customer's browser, not in this call: the server creates an order, the client
 * pays against it, and confirmation arrives later by webhook. Collapsing that
 * into "accepted" would ship goods nobody has paid for; collapsing it into
 * "declined" would cancel orders that are about to succeed.
 *
 * <p>{@code properties} carries whatever the client needs to continue — for
 * Razorpay, the order id and publishable key that Checkout requires.
 */
public record GatewayResult(Outcome outcome, String gatewayReference,
                            String errorCode, String errorMessage,
                            Map<String, String> properties) {

    public enum Outcome { ACCEPT, REVIEW, DECLINE, ERROR }

    public GatewayResult {
        if (properties == null) properties = Map.of();
    }

    public boolean isAccepted() { return outcome == Outcome.ACCEPT; }

    public static GatewayResult accepted(String reference) {
        return new GatewayResult(Outcome.ACCEPT, reference, null, null, Map.of());
    }

    public static GatewayResult accepted(String reference, Map<String, String> properties) {
        return new GatewayResult(Outcome.ACCEPT, reference, null, null, properties);
    }

    public static GatewayResult declined(String code, String message) {
        return new GatewayResult(Outcome.DECLINE, null, code, message, Map.of());
    }

    public static GatewayResult error(String code, String message) {
        return new GatewayResult(Outcome.ERROR, null, code, message, Map.of());
    }

    public static GatewayResult pending(String reference) {
        return new GatewayResult(Outcome.REVIEW, reference, null, null, Map.of());
    }

    /** Awaiting the customer: the client needs {@code properties} to continue. */
    public static GatewayResult pending(String reference, Map<String, String> properties) {
        return new GatewayResult(Outcome.REVIEW, reference, null, null, properties);
    }
}
