package com.fashion.commerce.catalog.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Resolves the groupings a product belongs to, for pricing rule targeting.
 *
 * <p>Bulk by construction. The caller that needs this most is search indexing,
 * which prices a page of products at a time; a per-product signature would make
 * the obvious loop an N+1 and there would be nothing in the interface to
 * discourage it. A single-product read is a one-element collection.
 */
public interface ProductTargetingDirectory {

    /**
     * @return one entry per requested product that exists. A product with no
     *         brand, category, collection or pricing group is still present,
     *         carrying empty sets — absence means "no such product", which is a
     *         different thing from "belongs to nothing" and must not be conflated
     *         by a caller deciding whether a catch-all rule applies.
     */
    Map<UUID, ProductPricingTargets> targetsFor(Collection<UUID> productIds);
}
