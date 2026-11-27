package com.fashion.commerce.sales.web;

import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.security.CurrentCustomer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/storefront/v1/orders")
class OrderController {

    private final OrderPlacementService placement;
    private final OrderQueryService orders;
    private final StorefrontCartAccess cartAccess;

    OrderController(OrderPlacementService placement, OrderQueryService orders,
                    StorefrontCartAccess cartAccess) {
        this.placement = placement;
        this.orders = orders;
        this.cartAccess = cartAccess;
    }

    record PlaceOrder(
        @NotNull UUID cartId,
        @NotBlank String recipientName,
        // Phone, PIN and state formats depend on the country, so they are checked
        // by AddressRules at placement rather than by fixed patterns here.
        @NotBlank @Size(max = 20) String phone,
        @NotBlank @Size(max = 200) String line1,
        @Size(max = 200) String line2,
        @NotBlank @Size(max = 80) String city,
        /** GST state code — Indian addresses only. */
        String shipStateCode,
        @Size(max = 10) String postalCode,
        String guestEmail,
        @Pattern(regexp = "DELIVERY|PICKUP", message = "must be DELIVERY or PICKUP") String fulfilmentType,
        UUID pickupWarehouseId,
        /** ISO 3166-1 alpha-2; absent means India, as every client sent before it existed. */
        @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be a 2-letter ISO country code")
        String shipCountry,
        /** State or province outside India. */
        @Size(max = 80) String shipRegion) {}

    /**
     * Places the order. Works for guests and signed-in customers alike: the
     * customer id comes from the token when present and is never taken from the
     * body, so a guest cannot claim someone else's account.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrderView place(@Valid @RequestBody PlaceOrder request) {
        StoreContextHolder.require();
        // Placing an order spends the cart: only someone who may use it may.
        cartAccess.require(request.cartId());
        UUID customerId = CurrentCustomer.find().orElse(null);

        return placement.place(new PlaceOrderCommand(request.cartId(), request.recipientName(),
            request.phone(), request.line1(), request.line2(), request.city(),
            request.shipStateCode(), request.postalCode(), request.guestEmail(), customerId,
            request.fulfilmentType(), request.pickupWarehouseId(), request.shipCountry(),
            request.shipRegion()));
    }

    @GetMapping("/{orderNumber}")
    OrderView get(@PathVariable String orderNumber,
                  @RequestHeader(value = "X-Guest-Token", required = false) String guestToken) {
        StoreContextHolder.require();
        // A signed-in customer reads their own; a guest must present the token
        // issued at placement. Order numbers are sequential and thus guessable,
        // so neither path may fall back to a bare lookup by number.
        return CurrentCustomer.find()
            .map(customerId -> orders.byNumberForCustomer(orderNumber, customerId))
            .orElseGet(() -> orders.byNumberForGuest(orderNumber, guestToken));
    }

    @GetMapping
    List<OrderQueryService.OrderSummary> history() {
        StoreContextHolder.require();
        return orders.historyFor(CurrentCustomer.require());
    }
}
