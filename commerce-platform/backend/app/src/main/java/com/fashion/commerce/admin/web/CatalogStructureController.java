package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.CatalogOperationsService;
import com.fashion.commerce.catalog.api.CatalogStructureService;
import com.fashion.commerce.catalog.api.CatalogStructureService.CatalogSummary;
import com.fashion.commerce.catalog.api.CatalogStructureService.CatalogView;
import com.fashion.commerce.catalog.api.CatalogStructureService.CategoryNodeView;
import com.fashion.commerce.catalog.api.CatalogStructureService.CategoryProductView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Walking the catalog hierarchy: store → catalog → category → product.
 *
 * <p>One endpoint per level rather than one nested document, because the screen
 * opens a level at a time and the whole tree with products attached is the
 * entire catalogue.
 *
 * <p>The last level, a product's variants, is already
 * {@code GET /admin/v1/catalog/products/{code}/variants} and is not repeated
 * here.
 */
@RestController
class CatalogStructureController {

    private final CatalogStructureService structure;
    private final CatalogOperationsService operations;

    CatalogStructureController(CatalogStructureService structure,
                               CatalogOperationsService operations) {
        this.structure = structure;
        this.operations = operations;
    }

    /** Every catalog on the platform, with the storefronts that carry each. */
    @GetMapping("/admin/v1/catalogs")
    List<CatalogSummary> catalogs() {
        return structure.allCatalogs();
    }

    /** The catalogs this store carries. Empty is legitimate: a store need not have one yet. */
    @GetMapping("/admin/v1/stores/{storeCode}/catalogs")
    List<CatalogView> catalogsForStore(@PathVariable String storeCode) {
        return structure.catalogsForStore(storeCode);
    }

    @GetMapping("/admin/v1/catalogs/{catalogCode}/categories")
    List<CategoryNodeView> categories(@PathVariable String catalogCode) {
        return structure.categoryTree(catalogCode);
    }

    /**
     * @param storeCode which store's "live here" answer to include. Optional —
     *        without it every product still comes back, just with nothing
     *        claimed about where it is published.
     */
    @GetMapping("/admin/v1/categories/{categoryCode}/products")
    List<CategoryProductView> products(@PathVariable String categoryCode,
                                       @RequestParam(required = false) String storeCode) {
        return structure.productsInCategory(categoryCode, storeCode);
    }

    // ------------------------------------------------------------------ writes
    //
    // Through the audited facade rather than the catalog module directly: taking
    // a catalog off a store removes merchandise from a live storefront, and
    // moving a category changes what every storefront carrying either catalog
    // sells. Neither leaves a trace anywhere else.

    record CatalogRequest(@NotBlank String code, @NotBlank String name) {}
    record NameRequest(@NotBlank String name) {}
    record CatalogCodeRequest(@NotBlank String catalogCode) {}

    @PostMapping("/admin/v1/catalogs")
    java.util.Map<String, String> create(@Valid @RequestBody CatalogRequest request) {
        return java.util.Map.of("id",
            operations.create(request.code(), request.name()).toString());
    }

    @PutMapping("/admin/v1/catalogs/{code}")
    void rename(@PathVariable String code, @Valid @RequestBody NameRequest request) {
        operations.rename(code, request.name());
    }

    @PostMapping("/admin/v1/catalogs/{code}/archive")
    void archive(@PathVariable String code) {
        operations.archive(code);
    }

    @PostMapping("/admin/v1/catalogs/{code}/default")
    void makeDefault(@PathVariable String code) {
        operations.setDefault(code);
    }

    @PostMapping("/admin/v1/stores/{storeCode}/catalogs/{catalogCode}")
    void assignToStore(@PathVariable String storeCode, @PathVariable String catalogCode) {
        operations.assignToStore(catalogCode, storeCode);
    }

    @DeleteMapping("/admin/v1/stores/{storeCode}/catalogs/{catalogCode}")
    void removeFromStore(@PathVariable String storeCode, @PathVariable String catalogCode) {
        operations.removeFromStore(catalogCode, storeCode);
    }

    /** Moves one category. Its children keep the catalog they are in — see the service. */
    @PatchMapping("/admin/v1/categories/{categoryCode}/catalog")
    void moveCategory(@PathVariable String categoryCode,
                      @Valid @RequestBody CatalogCodeRequest request) {
        operations.moveCategory(categoryCode, request.catalogCode());
    }
}
