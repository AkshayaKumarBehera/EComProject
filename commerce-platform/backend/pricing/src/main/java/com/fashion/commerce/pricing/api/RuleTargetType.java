package com.fashion.commerce.pricing.api;

/**
 * What a rule is aimed at, narrowest first.
 *
 * <p>The point of the wider targets is that one row covers many SKUs: "25% off
 * shirts" is a single CATEGORY rule whatever the size of the category, which is
 * the whole reason this model exists instead of a materialized price matrix.
 */
public enum RuleTargetType {
    SKU,
    PRODUCT,
    PRODUCT_GROUP,
    COLLECTION,
    BRAND,
    CATEGORY,
    ALL_PRODUCTS;

    public int specificity() {
        return (values().length - ordinal()) * 10;
    }

    public boolean requiresTargetId() { return this != ALL_PRODUCTS; }
}
