package com.fashion.commerce.search.web;

import com.fashion.commerce.search.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * Search and faceted browse, both served from the index.
 *
 * <p>One endpoint for both, because they are one query. A category page is a
 * search filtered to a category; a results page is the same query with text.
 * Splitting them is how the two drift into different facet behaviour and
 * different sorting, which customers notice.
 */
@RestController
@RequestMapping("/storefront/v1/search")
class SearchController {

    private static final Set<String> RESERVED =
        Set.of("q", "category", "sort", "page", "size", "priceMin", "priceMax", "inStock",
               "minDiscountPercent");

    private final ProductSearchService search;
    private final StoreDirectory stores;

    SearchController(ProductSearchService search, StoreDirectory stores) {
        this.search = search;
        this.stores = stores;
    }

    /**
     * Type-ahead candidates for a partial term.
     *
     * <p>Separate from the search itself because the two answer different
     * questions. A search matches whole words through the text index, which is
     * right once someone has typed one — but a customer three letters in has not
     * finished a word yet, and full-text matching returns nothing for "kur". The
     * suggestion query matches on prefix and substring instead, so the list
     * appears while it can still save typing.
     *
     * <p>Each candidate carries how many products it would find, because a
     * suggestion leading to one result and one leading to forty are different
     * offers and the customer should be able to tell them apart.
     */
    @GetMapping("/suggestions")
    List<ProductSearchService.Suggestion> suggestions(
            @RequestParam String term,
            @RequestParam(defaultValue = "8") int max) {

        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));

        // Two characters match most of the catalogue, so the list would be noise
        // and the query would scan for it. An empty answer is the honest one.
        String trimmed = term == null ? "" : term.trim();
        if (trimmed.length() < 3) return List.of();

        return search.suggest(storeId, trimmed, Math.clamp(max, 1, 20));
    }

    @GetMapping
    SearchResult search(@RequestParam(required = false) String q,
                        @RequestParam(required = false) String category,
                        @RequestParam(required = false) String sort,
                        @RequestParam(required = false) BigDecimal priceMin,
                        @RequestParam(required = false) BigDecimal priceMax,
                        @RequestParam(required = false) Integer minDiscountPercent,
                        @RequestParam(required = false) Boolean inStock,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "24") int size,
                        @RequestParam MultiValueMap<String, String> allParams) {

        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));

        // Null on the legacy X-Store path, where the search stays store-wide.
        UUID marketId = CommerceContextHolder.find().map(CommerceContext::marketId).orElse(null);
        UUID websiteMarketId = CommerceContextHolder.find()
            .map(CommerceContext::websiteMarketId).orElse(null);

        return search.search(new SearchQuery(storeId, marketId, websiteMarketId,
            context.currency().getCurrencyCode(), q, category,
            attributesFrom(allParams), priceMin, priceMax, minDiscountPercent, inStock,
            sort, page, size));
    }

    /**
     * Facet selections arrive as their own parameters — {@code ?fabric=cotton,linen}
     * — because that URL is the thing a customer copies into a message.
     *
     * <p>Anything unrecognised is ignored rather than rejected: tracking
     * parameters get appended to shared links constantly, and a search that 400s
     * because of a {@code utm_source} is worse than one that disregards it.
     */
    private Map<String, Set<String>> attributesFrom(MultiValueMap<String, String> params) {
        Map<String, Set<String>> attributes = new LinkedHashMap<>();
        params.forEach((key, values) -> {
            if (RESERVED.contains(key)) return;
            Set<String> codes = values.stream()
                .flatMap(v -> Arrays.stream(v.split(",")))
                .map(String::trim).filter(v -> !v.isEmpty())
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
            if (!codes.isEmpty()) attributes.put(key, codes);
        });
        return attributes;
    }
}
