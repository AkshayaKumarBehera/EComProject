package com.fashion.commerce.catalog.api;

import java.util.List;

/**
 * One attribute of a product, flattened for display. Multi-valued attributes
 * carry several values.
 *
 * <p>Both {@code code} and {@code name} are carried: the code is what a facet
 * filter and a URL are built from and must stay stable, the name is what a
 * customer reads and is free to be re-translated. Collapsing them would make a
 * copy change break every saved filter link.
 */
public record ProductAttribute(String code, String name, String dataType, String unit,
                               boolean facetable, List<String> values) {}
