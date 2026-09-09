package com.fashion.commerce.storefront.web;

import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.OrderView;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentCustomer;
import com.fashion.commerce.shared.store.StoreDirectory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Starting payment for a placed order.
 *
 * <p>Lives in the application rather than in the payment module because it
 * composes two bounded contexts: sales decides whether this caller owns the
 * order, payment decides what happens to the money. Giving payment a dependency
 * on sales to answer an ownership question would tie them together for no gain.
 *
 * <p>Kept separate from order placement on purpose. The roadmap calls for
 * checkout as independently callable steps, and payment is the step most likely
 * to be retried: a customer who abandons Razorpay's Checkout and comes back must
 * be able to start payment again without placing a second order.
 */
@RestController
@RequestMapping("/storefront/v1/orders")
class CheckoutController {

    private final OrderQueryService orders;
    private final PaymentService payments;
    private final StoreDirectory stores;

    CheckoutController(OrderQueryService orders, PaymentService payments,
                       StoreDirectory stores) {
        this.orders = orders;
        this.payments = payments;
        this.stores = stores;
    }

    record StartPayment(@NotBlank String methodType) {}

    /**
     * Authorises payment and returns whatever the browser needs to continue.
     *
     * <p>The amount comes from the order, never from the request. A client that
     * could name its own amount could pay ₹1 for a ₹5,000 order, and no amount
     * of validation downstream recovers from having accepted it.
     */
    @PostMapping("/{orderNumber}/payment")
    PaymentView startPayment(@PathVariable String orderNumber,
                             @RequestHeader(value = "X-Guest-Token", required = false)
                             String guestToken,
                             @Valid @RequestBody StartPayment request) {
        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));

        OrderView order = ownedOrder(orderNumber, guestToken);

        return payments.authorize(order.id(), storeId, request.methodType(),
            order.grandTotal(), context.currency().getCurrencyCode());
    }

    @GetMapping("/{orderNumber}/payment")
    PaymentView payment(@PathVariable String orderNumber,
                        @RequestHeader(value = "X-Guest-Token", required = false)
                        String guestToken) {
        OrderView order = ownedOrder(orderNumber, guestToken);
        return payments.forOrder(order.id())
            .orElseThrow(() -> BusinessException.notFound("Payment", orderNumber));
    }

    /**
     * The order, if this caller owns it.
     *
     * <p>Order numbers come from a sequence and are therefore guessable, so
     * ownership is part of the lookup rather than a check afterwards — a
     * stranger's order number behaves exactly like one that does not exist.
     */
    private OrderView ownedOrder(String orderNumber, String guestToken) {
        return CurrentCustomer.find()
            .map(customerId -> orders.byNumberForCustomer(orderNumber, customerId))
            .orElseGet(() -> orders.byNumberForGuest(orderNumber, guestToken));
    }
}
