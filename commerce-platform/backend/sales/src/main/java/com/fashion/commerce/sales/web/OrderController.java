package com.fashion.commerce.sales.web;

import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.security.CurrentCustomer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/storefront/v1/orders")
class OrderController {

    private final OrderPlacementService placement;
    private final OrderQueryService orders;

    OrderController(OrderPlacementService placement, OrderQueryService orders) {
        this.placement = placement;
        this.orders = orders;
    }

    record PlaceOrder(
        @NotNull UUID cartId,
        @NotBlank String recipientName,
        @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$",
                           message = "must be a 10-digit Indian mobile number") String phone,
        @NotBlank String line1,
        String line2,
        @NotBlank String city,
        @NotBlank @Pattern(regexp = "^[0-9]{2}$",
                           message = "must be a 2-digit GST state code") String shipStateCode,
        @NotBlank @Pattern(regexp = "^[1-9][0-9]{5}$",
                           message = "must be a valid 6-digit PIN code") String postalCode,
        String guestEmail,
        @Pattern(regexp = "DELIVERY|PICKUP", message = "must be DELIVERY or PICKUP") String fulfilmentType,
        UUID pickupWarehouseId) {}

    /**
     * Places the order. Works for guests and signed-in customers alike: the
     * customer id comes from the token when present and is never taken from the
     * body, so a guest cannot claim someone else's account.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrderView place(@Valid @RequestBody PlaceOrder request) {
        StoreContextHolder.require();
        UUID customerId = CurrentCustomer.find().orElse(null);

        return placement.place(new PlaceOrderCommand(request.cartId(), request.recipientName(),
            request.phone(), request.line1(), request.line2(), request.city(),
            request.shipStateCode(), request.postalCode(), request.guestEmail(), customerId,
            request.fulfilmentType(), request.pickupWarehouseId()));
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
