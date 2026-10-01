package com.fashion.commerce.catalog.web;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.util.*;

/**
 * Navigation and listing endpoints.
 *
 * <p>Both are store-scoped: the navigation tree is shared, but a listing shows
 * only what is published to this store, so the same category returns different
 * products per brand.
 */
@RestController
@RequestMapping("/storefront/v1")
class CatalogBrowseController {

    private final CatalogNavigationService navigation;
    private final ProductListingService listings;
    private final StoreDirectory stores;

    CatalogBrowseController(CatalogNavigationService navigation,
                            ProductListingService listings, StoreDirectory stores) {
        this.navigation = navigation;
        this.listings = listings;
        this.stores = stores;
    }

    /** The whole tree in one call — the mega menu needs it on first paint. */
    @GetMapping("/navigation")
    List<CategoryNode> navigation() {
        StoreContext context = StoreContextHolder.require();
        return navigation.navigationTree(storeIdOf(context), context.locale().toLanguageTag());
    }

    @GetMapping("/categories/{code}")
    CategoryNode category(@PathVariable String code) {
        StoreContext context = StoreContextHolder.require();
        return navigation.category(code, storeIdOf(context), context.locale().toLanguageTag())
            .orElseThrow(() -> BusinessException.notFound("Category", code));
    }

    @GetMapping("/categories/{code}/breadcrumb")
    List<CategoryNode> breadcrumb(@PathVariable String code) {
        StoreContext context = StoreContextHolder.require();
        return navigation.breadcrumb(code, storeIdOf(context), context.locale().toLanguageTag());
    }

    private UUID storeIdOf(StoreContext context) {
        return stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
    }

    /**
     * The listing, filtered.
     *
     * <p>Facet selections arrive as their own query parameters — {@code
     * ?fabric=cotton,linen&occasion=festive} — rather than one packed {@code
     * filter} string. That keeps the URL readable and shareable, which is what
     * a filtered listing URL is for.
     *
     * <p>Anything that is not a known facet is ignored rather than rejected:
     * tracking parameters get appended to shared links constantly, and a listing
     * that 400s because of a {@code utm_source} is worse than one that quietly
     * disregards it.
     */
    /**
     * Tiles for products the client names, priced for the current market.
     *
     * <p>Serves the "recently viewed" rail, whose membership lives in the
     * shopper's browser. The browser remembers <em>which</em> products; it must
     * not remember what they cost. A stored price is stale the moment a
     * merchandiser edits it and wrong the moment the shopper changes country —
     * which is how a rail came to show $33.99 beside ₹2,999.
     */
    @GetMapping("/products")
    ProductPage byCodes(@RequestParam List<String> codes) {
        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
        UUID marketId = CommerceContextHolder.find().map(CommerceContext::marketId).orElse(null);

        return listings.byCodes(codes, storeId, marketId,
            context.currency().getCurrencyCode(), context.locale().toLanguageTag());
    }

    @GetMapping("/categories/{code}/products")
    ProductPage products(@PathVariable String code,
                         @RequestParam(defaultValue = "newest") String sort,
                         @RequestParam(required = false) BigDecimal priceMin,
                         @RequestParam(required = false) BigDecimal priceMax,
                         @RequestParam(required = false) Integer minDiscountPercent,
                         @RequestParam(defaultValue = "0") int page,
                         @RequestParam(defaultValue = "24") int size,
                         @RequestParam MultiValueMap<String, String> allParams) {
        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));

        // Null on the legacy X-Store path, where the listing stays store-wide.
        UUID marketId = CommerceContextHolder.find().map(CommerceContext::marketId).orElse(null);

        return listings.inCategoryForMarket(code, storeId, marketId,
            context.currency().getCurrencyCode(), context.locale().toLanguageTag(),
            filterFrom(allParams, priceMin, priceMax, minDiscountPercent), sort, page, size);
    }

    private static final Set<String> RESERVED =
        Set.of("sort", "page", "size", "priceMin", "priceMax", "minDiscountPercent");

    private ProductFilter filterFrom(MultiValueMap<String, String> params,
                                     BigDecimal priceMin, BigDecimal priceMax,
                                     Integer minDiscountPercent) {
        Map<String, Set<String>> attributes = new LinkedHashMap<>();
        params.forEach((key, values) -> {
            if (RESERVED.contains(key)) return;
            // Repeated (?fabric=cotton&fabric=linen) and comma-separated
            // (?fabric=cotton,linen) both work — links get built both ways and
            // neither is worth a support ticket.
            Set<String> codes = values.stream()
                .flatMap(v -> Arrays.stream(v.split(",")))
                .map(String::trim).filter(v -> !v.isEmpty())
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
            if (!codes.isEmpty()) attributes.put(key, codes);
        });
        return new ProductFilter(attributes, priceMin, priceMax, minDiscountPercent);
    }
}
