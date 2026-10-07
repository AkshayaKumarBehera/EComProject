package com.fashion.commerce.storefront.web;

import com.fashion.commerce.sales.api.OrderView;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentCustomer;
import com.fashion.commerce.store.api.StoreDirectory;
import com.fashion.commerce.storefront.ExpressCheckout;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Express checkout: use the signed-in customer's default shipping and billing
 * addresses instead of the address step. See {@link ExpressCheckout} for the
 * rules and why the addresses are never taken from the request.
 *
 * <p>Under {@code /storefront/**} like the rest of checkout; the customer is
 * read from the token when there is one, never from the body.
 */
@RestController
@RequestMapping("/storefront/v1/checkout/express")
class ExpressCheckoutController {

    private final ExpressCheckout express;
    private final StoreDirectory stores;

    ExpressCheckoutController(ExpressCheckout express, StoreDirectory stores) {
        this.express = express;
        this.stores = stores;
    }

    /** Whether express checkout is available to this shopper, and for which addresses. */
    @GetMapping
    ExpressCheckout.Offer offer() {
        return express.offer(storeId(), CurrentCustomer.find());
    }

    /** Only the cart: the addresses are the customer's defaults, chosen by the server. */
    record ExpressOrder(@NotNull UUID cartId) {}

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderView place(@Valid @RequestBody ExpressOrder request) {
        return express.place(storeId(), CurrentCustomer.find(), request.cartId());
    }

    private UUID storeId() {
        StoreContext context = StoreContextHolder.require();
        return stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
    }
}
