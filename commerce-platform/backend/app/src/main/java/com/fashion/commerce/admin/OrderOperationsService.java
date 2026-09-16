package com.fashion.commerce.admin;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.ConsignmentDispatchService;
import com.fashion.commerce.sales.api.ConsignmentDispatchService.DispatchCommand;
import com.fashion.commerce.sales.api.ConsignmentDispatchService.DispatchView;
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
    private final ConsignmentDispatchService dispatch;
    private final StaffAudit audit;

    OrderOperationsService(OrderQueryService orders, OrderAdminService orderAdmin,
                           PaymentService payments, InventoryService inventory,
                           ConsignmentDispatchService dispatch, StaffAudit audit) {
        this.dispatch = dispatch;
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

    /**
     * Hands one parcel to its fulfilment source — an owned DC, a 3PL operator
     * or a drop-ship vendor, decided by the warehouse rather than by the
     * operator (see {@code ConsignmentDispatchService}).
     *
     * <p>Audited with the mode and the partner's own reference, because "who
     * did we actually give this to" is the first question asked when a parcel
     * goes missing, and the warehouse it was sourced from may have been
     * re-contracted since.
     */
    @Transactional
    public DispatchView dispatchConsignment(String orderNumber, String consignmentCode,
                                            String carrier, String trackingId) {
        DispatchView view = dispatch.dispatch(
            new DispatchCommand(orderNumber, consignmentCode, carrier, trackingId));

        Map<String, String> detail = new java.util.HashMap<>();
        detail.put("consignment", view.consignmentCode());
        detail.put("fulfilmentMode", view.fulfilmentMode());
        if (view.partnerCode() != null) detail.put("partner", view.partnerCode());
        if (view.partnerReference() != null) detail.put("partnerReference", view.partnerReference());
        if (view.carrier() != null) detail.put("carrier", view.carrier());
        if (view.trackingId() != null) detail.put("tracking", view.trackingId());
        audit.record("CONSIGNMENT_DISPATCHED", "ORDER", orderNumber, detail);

        return view;
    }

    /** Stages a parcel at a 3PL without releasing it — see {@code ConsignmentDispatchService.prepare}. */
    @Transactional
    public DispatchView prepareConsignment(String orderNumber, String consignmentCode) {
        DispatchView view = dispatch.prepare(orderNumber, consignmentCode);
        audit.record("CONSIGNMENT_PREPARED", "ORDER", orderNumber, Map.of(
            "consignment", view.consignmentCode(),
            "partnerReference", String.valueOf(view.partnerReference())));
        return view;
    }

    /**
     * Points a back order at a warehouse. Audited because it is a human
     * re-sourcing decision after a warehouse proved it could not fill the
     * units — not something the sourcing tiers chose.
     */
    @Transactional
    public DispatchView sourceConsignment(String orderNumber, String consignmentCode,
                                          String warehouseCode) {
        DispatchView view = dispatch.source(orderNumber, consignmentCode, warehouseCode);
        audit.record("CONSIGNMENT_SOURCED", "ORDER", orderNumber, Map.of(
            "consignment", consignmentCode, "warehouse", warehouseCode));
        return view;
    }
}
