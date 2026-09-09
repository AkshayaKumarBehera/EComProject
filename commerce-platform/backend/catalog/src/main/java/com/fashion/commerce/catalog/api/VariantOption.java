package com.fashion.commerce.catalog.api;

import java.util.Map;
import java.util.UUID;

/**
 * One sellable SKU, as the product page needs to offer it.
 *
 * <p>{@code axes} maps axis code to value code — {@code {size: "M", color:
 * "navy-blue"}}. A map rather than named fields because the axes are per
 * category: footwear has a size axis with entirely different values, and a
 * saree has no size axis at all. Hard-coding size and colour would work until
 * the first product that has neither.
 */
public record VariantOption(UUID id, String sku, Map<String, String> axes,
                            int position, String status) {

    public boolean isSellable() { return "ACTIVE".equals(status); }

    public String axis(String code) { return axes.get(code); }
}
