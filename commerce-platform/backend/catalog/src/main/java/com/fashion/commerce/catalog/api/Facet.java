package com.fashion.commerce.catalog.api;

import java.util.List;

/**
 * One filterable attribute with its available values and their counts.
 *
 * <p>A value with a count of zero is omitted rather than shown greyed out. On a
 * fashion listing the facet lists are long — a dozen fabrics, a dozen occasions
 * — and padding them with dead options makes the useful ones harder to find.
 */
public record Facet(String code, String name, List<Facet.Value> values) {

    /** {@code selected} is carried so the UI does not have to re-derive it from the URL. */
    public record Value(String code, String label, long count, boolean selected) {}
}
