package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.OrderOperationsService;
import com.fashion.commerce.admin.OrderOperationsService.AdminOrderDetail;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.OrderQueryService.AdminOrderPage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * Every order in the store, for staff who need to see across customers
 * rather than one shopper's own history — customer service triage and admin
 * oversight, not the storefront's self-service order lookup.
 */
@RestController
@RequestMapping("/admin/v1/orders")
class OrderAdminController {

    private final OrderQueryService orders;
    private final OrderOperationsService operations;

    OrderAdminController(OrderQueryService orders, OrderOperationsService operations) {
        this.orders = orders;
        this.operations = operations;
    }

    @GetMapping
    AdminOrderPage all(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "20") int size) {
        return orders.findAll(page, size);
    }

    /** Line items, shipping address, consignments and the payment ledger together — the detail screen behind the list. */
    @GetMapping("/{orderNumber}")
    AdminOrderDetail one(@PathVariable String orderNumber) {
        return operations.detail(orderNumber);
    }

    record RefundRequest(@NotNull @Positive BigDecimal amount) {}

    /**
     * A direct refund, outside the Returns flow — ADMIN-only, see
     * {@code SecurityConfig} and {@link OrderOperationsService}'s own note.
     */
    @PostMapping("/{orderNumber}/refund")
    PaymentView refund(@PathVariable String orderNumber, @Valid @RequestBody RefundRequest request) {
        return operations.refund(orderNumber, request.amount());
    }

    /**
     * Only valid before the order is picked — see {@code FulfilmentState}'s
     * own transition table, which this goes through and so inherits exactly.
     */
    @PostMapping("/{orderNumber}/cancel")
    void cancel(@PathVariable String orderNumber) {
        operations.cancel(orderNumber);
    }
}
