package com.fashion.commerce.search.api;

import java.math.BigDecimal;
import java.util.*;

/**
 * One search or browse request.
 *
 * <p>Browsing a category and searching for text are the same query with
 * different fields set, which is why there is one type rather than two. A
 * category page is a search filtered to a category with no text; a search
 * results page is the same query with text and no category. Keeping them
 * separate is how the two ends up with different facet behaviour and different
 * sorting, which customers notice.
 *
 * <p>Deliberately engine-neutral: nothing here names PostgreSQL or
 * Elasticsearch, so the port can be re-implemented without the callers moving.
 */
public record SearchQuery(UUID storeId,
                          String text,
                          String categoryCode,
                          Map<String, Set<String>> attributes,
                          BigDecimal priceMin,
                          BigDecimal priceMax,
                          /** Whole percentage points, e.g. 20 for "20% off or more". */
                          Integer minDiscountPercent,
                          Boolean inStockOnly,
                          String sort,
                          int page,
                          int size) {

    /** Sorts the port promises to honour. Anything else falls back to relevance. */
    public static final Set<String> SORTS =
        Set.of("relevance", "newest", "price_asc", "price_desc", "rating", "name");

    public SearchQuery {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        page = Math.max(page, 0);
        size = Math.min(Math.max(size, 1), 96);
        sort = sort == null || !SORTS.contains(sort) ? defaultSort(text) : sort;
    }

    /**
     * Relevance means nothing without a query, so a bare category page sorts by
     * newest instead — otherwise every browse page would be ordered by a score
     * that is identical for every row.
     */
    private static String defaultSort(String text) {
        return text == null || text.isBlank() ? "newest" : "relevance";
    }

    public boolean hasText() { return text != null && !text.isBlank(); }

    public static SearchQuery inCategory(UUID storeId, String categoryCode, int page, int size) {
        return new SearchQuery(storeId, null, categoryCode, Map.of(), null, null, null,
            null, null, page, size);
    }

    /** The same query with one attribute's selection dropped — see {@link Facets}. */
    public SearchQuery without(String attributeCode) {
        if (!attributes.containsKey(attributeCode)) return this;
        Map<String, Set<String>> remaining = new LinkedHashMap<>(attributes);
        remaining.remove(attributeCode);
        return new SearchQuery(storeId, text, categoryCode, remaining, priceMin, priceMax,
            minDiscountPercent, inStockOnly, sort, page, size);
    }

    public Set<String> selected(String attributeCode) {
        return attributes.getOrDefault(attributeCode, Set.of());
    }
}
