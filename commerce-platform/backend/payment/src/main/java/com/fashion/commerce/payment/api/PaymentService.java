package com.fashion.commerce.payment.api;

import java.math.BigDecimal;
import java.util.UUID;

public interface PaymentService {

    /**
     * Authorises payment for an order against the store's merchant account,
     * which is recorded on the transaction and used for every later operation.
     */
    PaymentView authorize(UUID orderId, UUID storeId, String methodType,
                          BigDecimal amount, String currency);

    /**
     * Authorises through one specifically selected merchant account.
     *
     * <p>The market payment configuration may pin a method to an account. The
     * account is still validated as an active route for the store and method;
     * this parameter narrows routing, it never bypasses it.
     */
    PaymentView authorize(UUID orderId, UUID storeId, String methodType,
                          BigDecimal amount, String currency, UUID merchantAccountId);

    PaymentView capture(UUID transactionId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException when the amount
     *         exceeds what remains refundable — a refund larger than the capture
     *         is a loss, not an edge case
     */
    PaymentView refund(UUID transactionId, BigDecimal amount);

    /**
     * Refunds and returns the ledger entry that recorded it.
     *
     * <p>A transaction accumulates several refunds — a partial return today and
     * another next week — so a caller that has to reference "the refund" needs
     * the entry, not the transaction. Pointing a return at the transaction id
     * says only that money went back at some point, which is not enough to
     * reconcile one return against one movement.
     */
    RefundReceipt refundAndRecord(UUID transactionId, BigDecimal amount);

    /** The refund as posted: the ledger entry, and the payment after it. */
    record RefundReceipt(UUID entryId, PaymentView payment) {}

    PaymentView voidAuthorization(UUID transactionId);

    PaymentView byId(UUID transactionId);

    /**
     * The most recent payment attempt for an order, if any.
     *
     * <p>Lets a customer who abandoned the provider's checkout resume rather
     * than place a second order.
     */
    java.util.Optional<PaymentView> forOrder(UUID orderId);
}
