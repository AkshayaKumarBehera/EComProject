package com.fashion.commerce.catalog.api;

import java.math.BigDecimal;
import java.util.*;

/**
 * What the customer has narrowed a listing to.
 *
 * <p>Values within one attribute are OR-ed and attributes are AND-ed together —
 * "cotton or linen, and festive". That is what a shopper means by ticking two
 * fabrics, and the opposite convention (AND within an attribute) would return
 * nothing for almost every pair.
 *
 * <p>Attribute codes are used rather than labels because a filter ends up in a
 * URL that gets shared and bookmarked. A link must not break when someone
 * retitles a facet from "Craft" to "Craft technique".
 */
public record ProductFilter(Map<String, Set<String>> attributes,
                            BigDecimal priceMin, BigDecimal priceMax,
                            /** Whole percentage points, e.g. 20 for "20% off or more". */
                            Integer minDiscountPercent) {

    public ProductFilter {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    public static ProductFilter none() { return new ProductFilter(Map.of(), null, null, null); }

    public boolean isEmpty() {
        return attributes.isEmpty() && priceMin == null && priceMax == null
            && minDiscountPercent == null;
    }

    /**
     * The same filter with one attribute's selection dropped.
     *
     * <p>This is what makes a facet list usable: the counts beside "Linen" have
     * to be computed as though only the <em>other</em> filters were applied.
     * Counting with a facet's own selection included collapses it to the one
     * value already chosen, and the customer can then never widen it — the
     * classic dead-end facet.
     */
    public ProductFilter without(String attributeCode) {
        if (!attributes.containsKey(attributeCode)) return this;
        Map<String, Set<String>> remaining = new LinkedHashMap<>(attributes);
        remaining.remove(attributeCode);
        return new ProductFilter(remaining, priceMin, priceMax, minDiscountPercent);
    }

    public Set<String> selected(String attributeCode) {
        return attributes.getOrDefault(attributeCode, Set.of());
    }
}
