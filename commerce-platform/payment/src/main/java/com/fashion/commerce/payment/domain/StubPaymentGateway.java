package com.fashion.commerce.payment.domain;

import com.fashion.commerce.payment.api.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stands in for a real aggregator until one is contracted.
 *
 * <p>Registered by {@code PaymentGatewayConfiguration} only when no other
 * {@link PaymentGateway} bean exists, so adding the Razorpay adapter replaces it
 * without touching any calling code — which is the whole reason the port exists
 * before the provider does.
 *
 * <p>It honours idempotency keys for real, replaying the first outcome rather
 * than acting twice. A stub that ignored them would let a double-charge bug pass
 * every test and appear only in production.
 *
 * <p>Outcomes are driven by the amount so tests can force a decline
 * deterministically: an amount ending in .13 declines, .99 goes to review.
 * A time- or random-driven stub makes failure paths untestable.
 */
class StubPaymentGateway implements PaymentGateway {

    private final Map<String, GatewayResult> byIdempotencyKey = new ConcurrentHashMap<>();

    @Override
    public String name() { return "stub"; }

    @Override
    public GatewayResult authorize(GatewayRequest request) {
        return replayOrRun(request, () -> switch (cents(request.amount())) {
            case 13 -> GatewayResult.declined("insufficient_funds", "Card was declined");
            case 99 -> GatewayResult.pending(reference("auth"));
            default -> GatewayResult.accepted(reference("auth"));
        });
    }

    @Override
    public GatewayResult capture(GatewayRequest request) {
        return replayOrRun(request, () -> GatewayResult.accepted(reference("cap")));
    }

    @Override
    public GatewayResult refund(GatewayRequest request) {
        return replayOrRun(request, () -> GatewayResult.accepted(reference("rfnd")));
    }

    @Override
    public GatewayResult voidAuthorization(GatewayRequest request) {
        return replayOrRun(request, () -> GatewayResult.accepted(reference("void")));
    }

    private GatewayResult replayOrRun(GatewayRequest request,
                                      java.util.function.Supplier<GatewayResult> action) {
        return byIdempotencyKey.computeIfAbsent(request.idempotencyKey(), k -> action.get());
    }

    private static int cents(BigDecimal amount) {
        return amount.remainder(BigDecimal.ONE).movePointRight(2).abs().intValue();
    }

    private static String reference(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
    }
}
