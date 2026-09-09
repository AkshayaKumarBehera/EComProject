package com.fashion.commerce.payment.api;

/**
 * The provider port.
 *
 * <p>Every implementation must honour {@link GatewayRequest#idempotencyKey}:
 * repeating a call with the same key must return the original outcome rather
 * than performing the action again.
 *
 * <p>This interface exists before any real provider does, deliberately. The
 * aggregator decision has a procurement lead time measured in weeks, and a
 * direct integration written first would have to be unpicked from checkout,
 * refunds and reconciliation to add the second provider that success-rate
 * routing requires.
 */
public interface PaymentGateway {

    String name();

    /** Reserves funds without moving them. */
    GatewayResult authorize(GatewayRequest request);

    /** Moves previously authorised funds. */
    GatewayResult capture(GatewayRequest request);

    /** Returns captured funds, in whole or in part. */
    GatewayResult refund(GatewayRequest request);

    /** Releases an authorisation that will not be captured. */
    GatewayResult voidAuthorization(GatewayRequest request);
}
