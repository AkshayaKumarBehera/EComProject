package com.fashion.commerce.search.api;

import java.util.List;

/**
 * One filterable attribute with its values and counts.
 *
 * <p>Counts for a facet are computed with that facet's own selection excluded.
 * Counting with it included collapses the list to the value already chosen, and
 * the customer can then never widen the filter without clearing everything —
 * the classic dead-end facet.
 */
public record Facets(String code, String name, List<Facets.Value> values) {

    public record Value(String code, String label, long count, boolean selected) {}
}
