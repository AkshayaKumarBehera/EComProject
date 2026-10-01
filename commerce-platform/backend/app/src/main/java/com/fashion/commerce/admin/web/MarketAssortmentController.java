package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MarketOperationsService;
import com.fashion.commerce.catalog.api.ProductQueryService.AdminPublicationPage;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * A market's assortment — which products are still sold there.
 *
 * <p>Shaped like {@code WebsiteCatalogController} so the two screens behave the
 * same, but the verbs are withdraw/restore rather than publish/unpublish. The
 * underlying model only subtracts: a market can remove a product the store
 * published, never add one it did not.
 */
@RestController
@RequestMapping("/admin/v1/markets/{marketId}/products")
class MarketAssortmentController {

    private final MarketOperationsService operations;

    MarketAssortmentController(MarketOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    AdminPublicationPage list(@PathVariable UUID marketId,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size,
                              @RequestParam(required = false) String q) {
        return operations.listAssortment(marketId, page, size, q);
    }

    @PostMapping("/{code}/withdraw")
    void withdraw(@PathVariable UUID marketId, @PathVariable String code) {
        operations.withdrawFromMarket(marketId, code);
    }

    @PostMapping("/{code}/restore")
    void restore(@PathVariable UUID marketId, @PathVariable String code) {
        operations.restoreToMarket(marketId, code);
    }
}
