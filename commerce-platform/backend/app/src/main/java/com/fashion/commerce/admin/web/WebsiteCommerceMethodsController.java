package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.WebsiteCommerceMethodsService.DeliveryMethodView;
import com.fashion.commerce.store.api.WebsiteCommerceMethodsService.DeliveryModeRef;
import com.fashion.commerce.store.api.WebsiteCommerceMethodsService.MerchantAccountRef;
import com.fashion.commerce.store.api.WebsiteCommerceMethodsService.PaymentMethodView;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** A website's enabled payment and delivery methods — see {@code WebsiteCommerceMethodsService}'s own javadoc. */
@RestController
@RequestMapping("/admin/v1/websites/{websiteId}")
class WebsiteCommerceMethodsController {

    private final StoreOperationsService operations;

    WebsiteCommerceMethodsController(StoreOperationsService operations) {
        this.operations = operations;
    }

    record AccountRequest(UUID merchantAccountId) {}
    record ModeRequest(UUID deliveryModeId) {}
    record EnabledRequest(boolean enabled) {}

    @GetMapping("/payment-methods/available")
    List<MerchantAccountRef> availablePaymentMethods(@PathVariable UUID websiteId) {
        return operations.availableMerchantAccounts();
    }

    @GetMapping("/payment-methods")
    List<PaymentMethodView> paymentMethods(@PathVariable UUID websiteId) {
        return operations.listPaymentMethods(websiteId);
    }

    @PostMapping("/payment-methods")
    PaymentMethodView addPaymentMethod(@PathVariable UUID websiteId, @RequestBody AccountRequest request) {
        return operations.addPaymentMethod(websiteId, request.merchantAccountId());
    }

    @DeleteMapping("/payment-methods/{paymentMethodId}")
    void removePaymentMethod(@PathVariable UUID websiteId, @PathVariable UUID paymentMethodId) {
        operations.removePaymentMethod(paymentMethodId);
    }

    @PatchMapping("/payment-methods/{paymentMethodId}/default")
    PaymentMethodView setDefaultPaymentMethod(@PathVariable UUID websiteId, @PathVariable UUID paymentMethodId) {
        return operations.setDefaultPaymentMethod(paymentMethodId);
    }

    @PatchMapping("/payment-methods/{paymentMethodId}/enabled")
    PaymentMethodView setPaymentMethodEnabled(@PathVariable UUID websiteId, @PathVariable UUID paymentMethodId,
                                              @RequestBody EnabledRequest request) {
        return operations.setPaymentMethodEnabled(paymentMethodId, request.enabled());
    }

    @GetMapping("/delivery-methods/available")
    List<DeliveryModeRef> availableDeliveryMethods(@PathVariable UUID websiteId) {
        return operations.availableDeliveryModes();
    }

    @GetMapping("/delivery-methods")
    List<DeliveryMethodView> deliveryMethods(@PathVariable UUID websiteId) {
        return operations.listDeliveryMethods(websiteId);
    }

    @PostMapping("/delivery-methods")
    DeliveryMethodView addDeliveryMethod(@PathVariable UUID websiteId, @RequestBody ModeRequest request) {
        return operations.addDeliveryMethod(websiteId, request.deliveryModeId());
    }

    @DeleteMapping("/delivery-methods/{deliveryMethodId}")
    void removeDeliveryMethod(@PathVariable UUID websiteId, @PathVariable UUID deliveryMethodId) {
        operations.removeDeliveryMethod(deliveryMethodId);
    }

    @PatchMapping("/delivery-methods/{deliveryMethodId}/default")
    DeliveryMethodView setDefaultDeliveryMethod(@PathVariable UUID websiteId, @PathVariable UUID deliveryMethodId) {
        return operations.setDefaultDeliveryMethod(deliveryMethodId);
    }

    @PatchMapping("/delivery-methods/{deliveryMethodId}/enabled")
    DeliveryMethodView setDeliveryMethodEnabled(@PathVariable UUID websiteId, @PathVariable UUID deliveryMethodId,
                                                @RequestBody EnabledRequest request) {
        return operations.setDeliveryMethodEnabled(deliveryMethodId, request.enabled());
    }
}
