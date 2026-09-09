package com.fashion.commerce.sales.api;

import java.util.UUID;

/**
 * The one order-level admin write this module exposes today: cancellation.
 * Deliberately narrow — {@code CustomerOrder.status} has no other mutator,
 * and every other order-level admin action (a direct refund) is composed
 * one level up, in the app module's own facade, from read services and
 * {@code payment.api.PaymentService} rather than living here.
 */
public interface OrderAdminService {

    /**
     * Cancels an order that has not yet been picked — the same rule
     * {@link FulfilmentState}'s own transition table already enforces, which
     * this goes through rather than re-implementing.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if the order
     *         is unknown, or the transition is not valid from its current state
     */
    void cancel(UUID orderId);
}
