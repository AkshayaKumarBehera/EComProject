package com.fashion.commerce.catalog.api;

import java.util.List;

/**
 * One page of listing results.
 *
 * <p>Carries the total so the UI can render "1–48 of 312" and decide whether a
 * next page exists. Offset paging is adequate here — fashion listings are
 * browsed shallowly, and cursor paging would complicate the sort options for a
 * depth customers rarely reach.
 */
public record ProductPage(List<ProductListItem> items, List<Facet> facets,
                          int page, int size, long totalItems, String sort) {

    public int totalPages() { return size == 0 ? 0 : (int) Math.ceil((double) totalItems / size); }
    public boolean hasNext() { return (long) (page + 1) * size < totalItems; }
}
