package com.fashion.commerce.admin;

import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.OrderView;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Order writes, audited — the same reason {@link MerchandisingService} exists
 * rather than a controller calling a module directly. Kept separate from
 * that class since an order is not merchandise.
 *
 * <p>A direct refund here is ADMIN-only (see {@code SecurityConfig}) — a
 * bigger blast radius than the Returns flow's own refund, which at least
 * has an inspection step ahead of it. This is money moving on staff say-so
 * alone.
 */
@Service
public class OrderOperationsService {

    private final OrderQueryService orders;
    private final PaymentService payments;
    private final StaffAudit audit;

    OrderOperationsService(OrderQueryService orders, PaymentService payments, StaffAudit audit) {
        this.orders = orders;
        this.payments = payments;
        this.audit = audit;
    }

    public record AdminOrderDetail(OrderView order, PaymentView payment) {}

    @Transactional(readOnly = true)
    public AdminOrderDetail detail(String orderNumber) {
        OrderView order = orders.byNumberForAdmin(orderNumber)
            .orElseThrow(() -> BusinessException.notFound("Order", orderNumber));
        PaymentView payment = payments.forOrder(order.id()).orElse(null);
        return new AdminOrderDetail(order, payment);
    }

    @Transactional
    public PaymentView refund(String orderNumber, BigDecimal amount) {
        OrderView order = orders.byNumberForAdmin(orderNumber)
            .orElseThrow(() -> BusinessException.notFound("Order", orderNumber));
        PaymentView payment = payments.forOrder(order.id())
            .orElseThrow(() -> BusinessException.notFound("Payment", orderNumber));
        PaymentService.RefundReceipt receipt = payments.refundAndRecord(payment.transactionId(), amount);
        audit.record("ORDER_REFUNDED", "ORDER", orderNumber,
            Map.of("amount", amount.toPlainString(), "entryId", receipt.entryId().toString()));
        return receipt.payment();
    }
}
