package com.fashion.commerce.admin.web;

import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.sales.api.CartDirectory.AbandonedCartPage;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

/**
 * Read-only, on purpose — see {@code CartDirectory.abandoned}'s own note.
 * Carts are ephemeral; this is visibility for recovery outreach, not a
 * cart-management surface.
 */
@RestController
@RequestMapping("/admin/v1/carts")
class CartAdminController {

    private final CartDirectory carts;

    CartAdminController(CartDirectory carts) {
        this.carts = carts;
    }

    @GetMapping("/abandoned")
    AbandonedCartPage abandoned(@RequestParam(defaultValue = "24") long hours,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int size) {
        return carts.abandoned(Duration.ofHours(hours), page, size);
    }
}
