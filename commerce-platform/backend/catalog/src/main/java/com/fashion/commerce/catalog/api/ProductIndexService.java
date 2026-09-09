package com.fashion.commerce.catalog.api;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** The catalogue's read side for whoever is building a search index. */
public interface ProductIndexService {

    /**
     * Projects a batch of products as they appear in one store.
     *
     * <p>Products with no publicly resolvable price are omitted rather than
     * returned with nulls: a product nobody can buy must never reach a results
     * page, and filtering at the source keeps that rule in one place.
     */
    List<ProductIndexProjection> project(Collection<UUID> productIds, UUID storeId);

    /** Every product visible in a store — the backfill list. */
    List<UUID> publishedIn(UUID storeId);

    /** Which stores publish a product, so one change fans out to each index. */
    List<UUID> storesPublishing(UUID productId);

    /** Every product, published or not. Drives a from-nothing rebuild. */
    List<UUID> allProductIds();
}
