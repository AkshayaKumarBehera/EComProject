package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.catalog.api.CategoryNavigationService.NavigationOverride;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Which departments one storefront's menu carries.
 *
 * <p>Only the decisions are stored, so this lists overrides rather than the
 * whole menu: everything absent derives from what the store sells, and showing
 * derived entries here as if they were choices would invite an operator to
 * "confirm" them and quietly pin them for good.
 */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/navigation")
class StoreNavigationAdminController {

    private final StoreOperationsService operations;

    StoreNavigationAdminController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    List<NavigationOverride> overrides(@PathVariable UUID storeId) {
        return operations.listNavigationOverrides(storeId);
    }

    /** Every category and where it stands here — what the screen renders. */
    @GetMapping("/standing")
    List<com.fashion.commerce.catalog.api.CategoryNavigationService.NavigationStanding>
            standing(@PathVariable UUID storeId,
                     @RequestParam(defaultValue = "en-IN") String locale) {
        return operations.listNavigationStanding(storeId, locale);
    }

    @PostMapping("/{code}/show")
    void show(@PathVariable UUID storeId, @PathVariable String code) {
        operations.showInNavigation(storeId, code);
    }

    @PostMapping("/{code}/hide")
    void hide(@PathVariable UUID storeId, @PathVariable String code) {
        operations.hideFromNavigation(storeId, code);
    }

    /** Back to deriving — which may hide it, and that is the point. */
    @DeleteMapping("/{code}")
    void derive(@PathVariable UUID storeId, @PathVariable String code) {
        operations.deriveNavigation(storeId, code);
    }
}
