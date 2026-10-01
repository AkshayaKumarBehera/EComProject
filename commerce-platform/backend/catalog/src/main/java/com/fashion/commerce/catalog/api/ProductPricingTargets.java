package com.fashion.commerce.catalog.api;

import java.util.Set;
import java.util.UUID;

/**
 * Everything a pricing rule is allowed to aim at a product by.
 *
 * <p>Exists so Pricing can answer "does this rule apply to this product" without
 * reading catalogue tables itself. A rule saying "25% off shirts" is worthless
 * unless something can say which products are shirts, and the module that owns
 * categories, brands and collections is the only one entitled to answer.
 *
 * <h2>Categories are transitive</h2>
 *
 * {@code categoryIds} holds the product's direct categories <em>and every
 * ancestor of them</em>. A merchandiser who discounts SHIRTS means formal
 * shirts too; making the caller walk the tree would put the same recursion in
 * every consumer and let them disagree about it. Categories form a DAG here —
 * a category may have several parents — so this is a reachable-set, not a path.
 */
public record ProductPricingTargets(
    UUID productId,
    UUID brandId,
    Set<UUID> categoryIds,
    Set<UUID> collectionIds,
    Set<UUID> priceGroupIds
) {
    public ProductPricingTargets {
        categoryIds = categoryIds == null ? Set.of() : Set.copyOf(categoryIds);
        collectionIds = collectionIds == null ? Set.of() : Set.copyOf(collectionIds);
        priceGroupIds = priceGroupIds == null ? Set.of() : Set.copyOf(priceGroupIds);
    }

    public static ProductPricingTargets empty(UUID productId) {
        return new ProductPricingTargets(productId, null, Set.of(), Set.of(), Set.of());
    }

    /** Whether this product is reachable by a rule aimed at {@code targetId}. */
    public boolean matches(UUID targetId) {
        return targetId != null
            && (targetId.equals(brandId) || categoryIds.contains(targetId)
                || collectionIds.contains(targetId) || priceGroupIds.contains(targetId));
    }
}
