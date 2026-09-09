package com.fashion.commerce.payment.api;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One call to a payment provider.
 *
 * <p>{@code idempotencyKey} is mandatory rather than optional. Every provider
 * call may time out after the provider has already acted, so a retry without a
 * key is how a customer gets charged twice — and a double charge is the one
 * payment defect that cannot be quietly fixed later.
 */
public record GatewayRequest(String idempotencyKey, String merchantId,
                             UUID orderId, String orderReference,
                             BigDecimal amount, String currency,
                             String methodType, String instrumentToken,
                             String gatewayReference) {

    public GatewayRequest {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey is required for every gateway call");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
