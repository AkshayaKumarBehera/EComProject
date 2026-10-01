package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.Optional;

public interface CatalogNavigationService {

    // Every method takes the store. Categories are one shared taxonomy, but
    // which part of it a storefront offers is not shared: a category belongs to
    // a store's navigation when that store sells something in it or beneath it.
    // Scoping only the menu and leaving breadcrumbs global would let a trail
    // name departments the site does not carry.

    /** The full navigation tree from the top-level categories down. */
    List<CategoryNode> navigationTree(java.util.UUID storeId, String locale);

    /** One category with its immediate children — the category landing page. */
    Optional<CategoryNode> category(String code, java.util.UUID storeId, String locale);

    /** Ancestors from root to this category, for breadcrumbs. */
    List<CategoryNode> breadcrumb(String code, java.util.UUID storeId, String locale);

    /**
     * The trail to a product, via its primary category.
     *
     * <p>A product genuinely sits in several categories — a festive kurta is
     * under both Kurtas and Festive — so one has to be chosen. The lowest
     * {@code position} on {@code product_category} wins, which is the order a
     * merchandiser already controls, rather than whichever row the database
     * happened to return first.
     */
    List<CategoryNode> breadcrumbForProduct(String productCode, java.util.UUID storeId,
                                           String locale);
}
