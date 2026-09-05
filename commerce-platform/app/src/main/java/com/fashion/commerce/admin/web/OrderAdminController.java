package com.fashion.commerce.admin.web;

import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.OrderQueryService.AdminOrderPage;
import org.springframework.web.bind.annotation.*;

/**
 * Every order in the store, for staff who need to see across customers
 * rather than one shopper's own history — customer service triage and admin
 * oversight, not the storefront's self-service order lookup.
 */
@RestController
@RequestMapping("/admin/v1/orders")
class OrderAdminController {

    private final OrderQueryService orders;

    OrderAdminController(OrderQueryService orders) {
        this.orders = orders;
    }

    @GetMapping
    AdminOrderPage all(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "20") int size) {
        return orders.findAll(page, size);
    }
}
