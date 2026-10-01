package com.fashion.commerce.occ.web;

import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.CategoryNode;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Catalogs. Sections 3.11.1–3.11.4.
 *
 * <p>SAP models a catalog with staged and online versions so that edits can be
 * prepared and then swapped live. This platform does not: a product is
 * published to a store or it is not, and that decision is per product rather
 * than per catalog snapshot — see {@code ProductPublishingService}.
 *
 * <p>So there is exactly one catalog with exactly one version, and it is
 * reported as such. The alternative — inventing a {@code Staged} version that
 * mirrors {@code Online} — would have a client offer merchandisers a publish
 * workflow that does nothing.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/catalogs")
class OccCatalogController {

    /** The single synthetic catalog. Named for the store it belongs to. */
    private static final String VERSION = "Online";

    private final CatalogNavigationService navigation;
    private final StoreDirectory stores;

    OccCatalogController(CatalogNavigationService navigation, StoreDirectory stores) {
        this.navigation = navigation;
        this.stores = stores;
    }

    // ---------------------------------------------------------------- 3.11.1

    @GetMapping
    OccDtos.CatalogList catalogs(@PathVariable String baseSiteId,
                                 @RequestParam(defaultValue = "DEFAULT") String fields) {
        return new OccDtos.CatalogList(List.of(catalog(baseSiteId)));
    }

    // ---------------------------------------------------------------- 3.11.2

    @GetMapping("/{catalogId}")
    OccDtos.Catalog catalog(@PathVariable String baseSiteId, @PathVariable String catalogId,
                            @RequestParam(defaultValue = "DEFAULT") String fields) {
        OccDtos.Catalog catalog = catalog(baseSiteId);
        if (!catalog.id().equalsIgnoreCase(catalogId)) {
            throw BusinessException.notFound("Catalog", catalogId);
        }
        return catalog;
    }

    // ---------------------------------------------------------------- 3.11.3

    @GetMapping("/{catalogId}/{catalogVersionId}")
    OccDtos.CatalogVersion version(@PathVariable String baseSiteId,
                                   @PathVariable String catalogId,
                                   @PathVariable String catalogVersionId,
                                   @RequestParam(defaultValue = "DEFAULT") String fields) {
        OccDtos.Catalog catalog = catalog(baseSiteId, catalogId, fields);
        return catalog.catalogVersions().stream()
            .filter(v -> v.id().equalsIgnoreCase(catalogVersionId)).findFirst()
            .orElseThrow(() -> BusinessException.notFound("CatalogVersion", catalogVersionId));
    }

    // ---------------------------------------------------------------- 3.11.4

    @GetMapping("/{catalogId}/{catalogVersionId}/categories/{categoryId}")
    OccDtos.CategoryHierarchy category(@PathVariable String baseSiteId,
                                       @PathVariable String catalogId,
                                       @PathVariable String catalogVersionId,
                                       @PathVariable String categoryId,
                                       @RequestParam(defaultValue = "DEFAULT") String fields) {
        version(baseSiteId, catalogId, catalogVersionId, fields);   // 404s before the lookup
        return navigation.category(categoryId, site(baseSiteId).id(), locale(baseSiteId))
            .map(OccCatalogController::hierarchy)
            .orElseThrow(() -> BusinessException.notFound("Category", categoryId));
    }

    // ---------------------------------------------------------------- detail

    private OccDtos.Catalog catalog(String baseSiteId) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        List<OccDtos.CategoryHierarchy> roots =
            navigation.navigationTree(site.id(), site.defaultLocale()).stream()
                .map(OccCatalogController::hierarchy).toList();

        String id = site.code() + "ProductCatalog";
        return new OccDtos.Catalog(id, site.code() + " Product Catalog",
            List.of(new OccDtos.CatalogVersion(VERSION, VERSION, roots)));
    }

    private static OccDtos.CategoryHierarchy hierarchy(CategoryNode node) {
        return new OccDtos.CategoryHierarchy(node.code(), node.name(),
            "/c/" + node.code(),
            node.children() == null ? List.of()
                : node.children().stream().map(OccCatalogController::hierarchy).toList());
    }

    private String locale(String baseSiteId) {
        return site(baseSiteId).defaultLocale();
    }

    private StoreDirectory.StoreRef site(String baseSiteId) {
        return stores.resolve(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
