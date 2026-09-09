package com.fashion.commerce.search.api;

import java.util.List;

/**
 * A page of results with the facets that describe it.
 *
 * <p>Facets travel with the page because they describe the same result set.
 * Fetching them separately guarantees they will eventually be computed against a
 * different one.
 */
public record SearchResult(List<SearchHit> hits, List<Facets> facets,
                           long totalHits, int page, int size, String sort,
                           String didYouMean) {

    public boolean hasNext() { return (long) (page + 1) * size < totalHits; }

    public int totalPages() { return size == 0 ? 0 : (int) Math.ceil((double) totalHits / size); }
}
