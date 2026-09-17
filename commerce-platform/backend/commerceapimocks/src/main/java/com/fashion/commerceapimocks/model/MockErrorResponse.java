package com.fashion.commerceapimocks.model;

import java.time.Instant;

/**
 * One error shape for every simulated failure, so a caller's error handling is
 * exercised against something consistent.
 *
 * <p>Note this is the <em>framework's</em> error body. An integration whose real
 * provider has its own error shape — Razorpay's {@code error.code}, Stripe's
 * {@code error.type} — overrides it, because the point of the mock is to make
 * the adapter's real parsing run.
 */
public record MockErrorResponse(String timestamp, int status, String code,
                                String message, String requestId) {

    public static MockErrorResponse of(int status, String code, String message, String requestId) {
        return new MockErrorResponse(Instant.now().toString(), status, code, message, requestId);
    }
}
