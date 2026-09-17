package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreAdminService;
import com.fashion.commerce.store.api.StoreAdminService.CheckoutConfiguration;
import com.fashion.commerce.store.api.StoreAdminService.StoreView;
import com.fashion.commerce.store.api.StoreAdminService.TaxConfiguration;
import com.fashion.commerce.store.api.StoreAdminService.StorePage;
import com.fashion.commerce.store.api.StoreStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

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
    StorePage list(@RequestParam(required = false) String q,
                   @RequestParam(required = false) StoreStatus status,
                   @RequestParam(required = false) String country,
                   @RequestParam(defaultValue = "0") int page,
                   @RequestParam(defaultValue = "25") int size,
                   @RequestParam(defaultValue = "updatedAt") String sort,
                   @RequestParam(defaultValue = "desc") String direction) {
        return stores.search(q, status, country, page, size, sort, direction);
    }

    @GetMapping("/{code}")
    StoreView one(@PathVariable String code) {
        return stores.find(code).orElseThrow(() -> BusinessException.notFound("Store", code));
    }

    record CreateStoreRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,59}") String code,
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "[a-z]{2,3}(-[A-Z]{2})?") String defaultLocale,
        @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String defaultCurrency,
        @NotBlank @Pattern(regexp = "[A-Za-z]{2}") String country,
        @NotBlank String timezone,
        @PositiveOrZero int returnWindowDays) {}

    @PostMapping
    StoreView create(@Valid @RequestBody CreateStoreRequest request) {
        return operations.createStore(request.code(), request.name(), request.defaultLocale(),
            request.defaultCurrency(), request.country(), request.timezone(), request.returnWindowDays());
    }

    // themeCode is constrained to the shape a stylesheet folder can have, because
    // it reaches the storefront as a theme lookup: lowercase, digits and hyphens
    // only, never a path. Omitting it leaves the store's current theme, so a
    // client written before themes existed keeps working rather than being
    // rejected — and no request can accidentally blank a store's identity.
    record UpdateStoreRequest(@NotBlank String name,
                              @NotBlank @Pattern(regexp = "[A-Za-z]{2}") String country,
                              @NotBlank String timezone,
                              @PositiveOrZero int returnWindowDays,
                              @Pattern(regexp = "[a-z0-9-]{1,40}") String themeCode,
                              // The same shape, for the same reason: this becomes a
                              // URL segment, so it may not carry a slash or a dot.
                              // Empty is allowed and means "take this store off the
                              // web"; omitting the field entirely leaves it alone.
                              @Pattern(regexp = "[a-z0-9-]{0,40}") String urlPath,
                              long expectedVersion) {}

    @PutMapping("/{code}")
    void update(@PathVariable String code, @Valid @RequestBody UpdateStoreRequest request) {
        operations.updateStore(code, request.name(), request.country(), request.timezone(),
            request.returnWindowDays(), request.themeCode(), request.urlPath(),
            request.expectedVersion());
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

    record StatusRequest(@NotNull StoreStatus status) {}

    @PatchMapping("/{code}/status")
    StoreView changeStatus(@PathVariable String code, @Valid @RequestBody StatusRequest request) {
        return operations.changeStoreStatus(code, request.status());
    }

    record DuplicateRequest(@NotBlank String code, @NotBlank String name) {}

    @PostMapping("/{code}/duplicate")
    StoreView duplicate(@PathVariable String code, @Valid @RequestBody DuplicateRequest request) {
        return operations.duplicateStore(code, request.code(), request.name());
    }

    @DeleteMapping("/{code}")
    void delete(@PathVariable String code) {
        operations.deleteStore(code);
    }
}
