package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreAdminService;
import com.fashion.commerce.store.api.StoreAdminService.CheckoutConfiguration;
import com.fashion.commerce.store.api.StoreAdminService.StoreView;
import com.fashion.commerce.store.api.StoreAdminService.TaxConfiguration;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * A store is a sales channel/storefront brand, not a physical location —
 * see {@code Store}'s own note. ADMIN-only: currency, locale and checkout
 * policy here are load-bearing for every price and cart in the system,
 * which is a different blast radius than a merchandiser's usual writes.
 */
@RestController
@RequestMapping("/admin/v1/stores")
class StoreAdminController {

    private final StoreOperationsService operations;
    private final StoreAdminService stores;

    StoreAdminController(StoreOperationsService operations, StoreAdminService stores) {
        this.operations = operations;
        this.stores = stores;
    }

    @GetMapping
    List<StoreView> list() {
        return stores.listAll();
    }

    @GetMapping("/{code}")
    StoreView one(@PathVariable String code) {
        return stores.find(code).orElseThrow(() -> BusinessException.notFound("Store", code));
    }

    record CreateStoreRequest(@NotBlank String code, @NotBlank String name,
                              @NotBlank String defaultLocale, @NotBlank String defaultCurrency,
                              @NotBlank String country, @NotBlank String timezone,
                              int returnWindowDays) {}

    @PostMapping
    StoreView create(@Valid @RequestBody CreateStoreRequest request) {
        return operations.createStore(request.code(), request.name(), request.defaultLocale(),
            request.defaultCurrency(), request.country(), request.timezone(), request.returnWindowDays());
    }

    record UpdateStoreRequest(@NotBlank String name, @NotBlank String country,
                              @NotBlank String timezone, int returnWindowDays, long expectedVersion) {}

    @PutMapping("/{code}")
    void update(@PathVariable String code, @Valid @RequestBody UpdateStoreRequest request) {
        operations.updateStore(code, request.name(), request.country(), request.timezone(),
            request.returnWindowDays(), request.expectedVersion());
    }

    record TaxConfigurationRequest(boolean netPricing, boolean externalTaxEnabled,
                                   boolean taxEstimationEnabled, long expectedVersion) {}

    @PutMapping("/{code}/tax")
    StoreView updateTax(@PathVariable String code, @RequestBody TaxConfigurationRequest request) {
        return operations.updateStoreTax(code,
            new TaxConfiguration(request.netPricing(), request.externalTaxEnabled(), request.taxEstimationEnabled()),
            request.expectedVersion());
    }

    record ConfigurationRequest(@NotBlank String orderProcessCode, @NotBlank String returnProcessCode,
                                boolean codEnabled, BigDecimal codSurcharge, BigDecimal codMaxOrderValue,
                                boolean customerAllowedToIgnoreSuggestions, boolean captchaCheckEnabled,
                                boolean expressCheckoutEnabled, String checkoutFlowGroup,
                                @NotBlank String pickupInStoreMode, boolean requestedRetrievalDateEnabled,
                                long expectedVersion) {}

    @PutMapping("/{code}/configuration")
    StoreView updateConfiguration(@PathVariable String code, @Valid @RequestBody ConfigurationRequest request) {
        return operations.updateStoreConfiguration(code, new CheckoutConfiguration(request.orderProcessCode(),
            request.returnProcessCode(), request.codEnabled(), request.codSurcharge(), request.codMaxOrderValue(),
            request.customerAllowedToIgnoreSuggestions(), request.captchaCheckEnabled(),
            request.expressCheckoutEnabled(), request.checkoutFlowGroup(), request.pickupInStoreMode(),
            request.requestedRetrievalDateEnabled()), request.expectedVersion());
    }

    @PostMapping("/{code}/activate")
    void activate(@PathVariable String code) {
        operations.activateStore(code);
    }

    @PostMapping("/{code}/deactivate")
    void deactivate(@PathVariable String code) {
        operations.deactivateStore(code);
    }
}
