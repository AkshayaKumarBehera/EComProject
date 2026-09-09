package com.fashion.commerce.admin;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.OrderAdminService;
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
    private final OrderAdminService orderAdmin;
    private final PaymentService payments;
    private final InventoryService inventory;
    private final StaffAudit audit;

    OrderOperationsService(OrderQueryService orders, OrderAdminService orderAdmin,
                           PaymentService payments, InventoryService inventory, StaffAudit audit) {
        this.orders = orders;
        this.orderAdmin = orderAdmin;
        this.payments = payments;
        this.inventory = inventory;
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

    /**
     * Cancels an order that has not yet been picked, and voids any
     * authorization on it — a cancellable order is never past PICKED, and
     * capture only ever happens at SHIPPED (see {@code PaymentCaptureOnDispatch}),
     * so a payment found here is always still AUTHORIZED, never CAPTURED, by
     * construction.
     *
     * <p>Also asks inventory to release whatever this order was holding, but
     * that call is a known no-op today: {@code DefaultOrderPlacementService}
     * reserves stock against the order's id before the order has been
     * persisted, so {@code order.getId()} is still null at that point and
     * every reservation's {@code ReservationRef} ends up carrying a random,
     * unrelated UUID instead — there is currently no way to find an order's
     * reservations back by its real id. Left in rather than removed: it is
     * the correct call, and fixing the reservation-linking bug (a change to
     * the order-placement path, not to cancellation) makes this work with no
     * change needed here.
     */
    @Transactional
    public void cancel(String orderNumber) {
        OrderView order = orders.byNumberForAdmin(orderNumber)
            .orElseThrow(() -> BusinessException.notFound("Order", orderNumber));

        orderAdmin.cancel(order.id());
        inventory.releaseAllFor("ORDER", order.id());

        payments.forOrder(order.id())
            .filter(p -> "AUTHORIZED".equals(p.status()))
            .ifPresent(p -> payments.voidAuthorization(p.transactionId()));

        audit.record("ORDER_CANCELLED", "ORDER", orderNumber, Map.of());
    }
}
