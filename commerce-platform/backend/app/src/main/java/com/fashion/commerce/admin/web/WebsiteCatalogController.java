package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.catalog.api.ProductQueryService.AdminPublicationPage;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * A website's own catalog visibility — {@code CatalogAdminController}'s
 * {@code /publications} endpoint, one level down at the Website. There is no
 * separate Catalog entity here for the same reason V19/V24 give: a product
 * either has a {@code product_website} row for this website or it doesn't.
 */
@RestController
@RequestMapping("/admin/v1/websites/{websiteId}/products")
class WebsiteCatalogController {

    private final StoreOperationsService operations;

    WebsiteCatalogController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    AdminPublicationPage list(@PathVariable UUID websiteId,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size,
                              @RequestParam(required = false) String q) {
        return operations.listWebsiteCatalog(websiteId, page, size, q);
    }

    @PostMapping("/{code}/publish")
    void publish(@PathVariable UUID websiteId, @PathVariable String code) {
        operations.publishToWebsite(websiteId, code);
    }

    @PostMapping("/{code}/unpublish")
    void unpublish(@PathVariable UUID websiteId, @PathVariable String code) {
        operations.unpublishFromWebsite(websiteId, code);
    }
}
