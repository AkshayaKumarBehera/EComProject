package com.fashion.commerce.sales.web;

import com.fashion.commerce.delivery.api.DeliveryOption;

import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Cart endpoints, open to guests.
 *
 * <p>No monetary value is ever accepted from the client. The request bodies here
 * carry a variant, a quantity and a choice of mode — the totals in the response
 * are computed server-side on every call, which is what makes them trustworthy.
 */
@RestController
@RequestMapping("/storefront/v1/carts")
class CartController {

    private final CartService carts;
    private final CheckoutOptionsService options;
    private final StoreDirectory stores;
    private final StorefrontCartAccess access;

    CartController(CartService carts, CheckoutOptionsService options, StoreDirectory stores,
                   StorefrontCartAccess access) {
        this.carts = carts;
        this.options = options;
        this.stores = stores;
        this.access = access;
    }

    record AddEntry(@NotNull UUID variantId, @Min(1) int quantity) {}
    record UpdateEntry(@Min(0) int quantity) {}
    record ChooseDeliveryMode(@NotBlank String deliveryModeCode) {}
    record ChoosePaymentMethod(@NotBlank String paymentMethod) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CartView create() {
        StoreContext context = StoreContextHolder.require();
        // The cart records the market it is born in. A cart bound afterwards has
        // already been priced against whatever the store default happened to be,
        // and on a catalogue priced per market it has no price at all.
        //
        // Null market is legitimate, not a failure: the X-Store path resolves no
        // market and such a cart prices store-wide, exactly as it always has.
        return carts.create(currentStoreId(context),
            context.currency().getCurrencyCode(), context.locale().toLanguageTag(),
            CommerceContextHolder.find().map(CartContext::from).orElse(CartContext.NONE));
    }

    @GetMapping("/{cartId}")
    CartView get(@PathVariable UUID cartId) {
        access.require(cartId);
        return carts.get(cartId);
    }

    @PostMapping("/{cartId}/entries")
    CartView addEntry(@PathVariable UUID cartId, @Valid @RequestBody AddEntry request) {
        access.require(cartId);
        return carts.addEntry(cartId, request.variantId(), request.quantity());
    }

    @PutMapping("/{cartId}/entries/{variantId}")
    CartView updateEntry(@PathVariable UUID cartId, @PathVariable UUID variantId,
                         @Valid @RequestBody UpdateEntry request) {
        access.require(cartId);
        return carts.updateQuantity(cartId, variantId, request.quantity());
    }

    @DeleteMapping("/{cartId}/entries/{variantId}")
    CartView removeEntry(@PathVariable UUID cartId, @PathVariable UUID variantId) {
        access.require(cartId);
        return carts.removeEntry(cartId, variantId);
    }

    @PutMapping("/{cartId}/delivery-mode")
    CartView setDeliveryMode(@PathVariable UUID cartId,
                             @Valid @RequestBody ChooseDeliveryMode request) {
        access.require(cartId);
        return carts.setDeliveryMode(cartId, request.deliveryModeCode());
    }

    @PutMapping("/{cartId}/payment-method")
    CartView setPaymentMethod(@PathVariable UUID cartId,
                              @Valid @RequestBody ChoosePaymentMethod request) {
        access.require(cartId);
        return carts.setPaymentMethod(cartId, request.paymentMethod());
    }

    @GetMapping("/{cartId}/delivery-options")
    List<DeliveryOption> deliveryOptions(@PathVariable UUID cartId) {
        access.require(cartId);
        return options.deliveryOptions(cartId);
    }

    @GetMapping("/{cartId}/payment-options")
    List<PaymentMethodOption> paymentOptions(@PathVariable UUID cartId) {
        access.require(cartId);
        return options.paymentOptions(cartId);
    }

    private UUID currentStoreId(StoreContext context) {
        return stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
    }
}
