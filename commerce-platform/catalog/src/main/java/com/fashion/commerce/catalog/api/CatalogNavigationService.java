package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.Optional;

public interface CatalogNavigationService {

    /** The full navigation tree from the top-level categories down. */
    List<CategoryNode> navigationTree(String locale);

    /** One category with its immediate children — the category landing page. */
    Optional<CategoryNode> category(String code, String locale);

    /** Ancestors from root to this category, for breadcrumbs. */
    List<CategoryNode> breadcrumb(String code, String locale);

    /**
     * The trail to a product, via its primary category.
     *
     * <p>A product genuinely sits in several categories — a festive kurta is
     * under both Kurtas and Festive — so one has to be chosen. The lowest
     * {@code position} on {@code product_category} wins, which is the order a
     * merchandiser already controls, rather than whichever row the database
     * happened to return first.
     */
    List<CategoryNode> breadcrumbForProduct(String productCode, String locale);
}
