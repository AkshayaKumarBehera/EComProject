package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.UUID;

/**
 * The catalog hierarchy, for a Backoffice that needs to walk it.
 *
 * <p>Store → catalog → category → product → variant. Each level answers only
 * for the one below it, because that is how the screen is used: an operator
 * opens a store, picks one of its catalogs, opens a department, and looks at
 * what is in it. Returning the whole tree with every product attached would
 * mean fetching the entire catalogue to render the first screen.
 *
 * <p>Read-only. Moving a category between catalogs, or a product between
 * categories, goes through the services that already own those writes and audit
 * them.
 */
public interface CatalogStructureService {

    /**
     * @param categoryCount every category in the catalog, at any depth.
     * @param productCount distinct products reachable through those categories.
     *        Distinct because a product sitting in both "Sarees" and "Festive"
     *        is one product in the catalog, not two.
     */
    record CatalogView(UUID id, String code, String name, String status,
                       boolean defaultCatalog, int position,
                       int categoryCount, int productCount) {}

    /**
     * @param productCount products directly in this category, not counting its
     *        children's. A department reads 0 because products hang off the
     *        leaves, and rolling the subtree up here would make every ancestor
     *        claim the same products.
     */
    record CategoryNodeView(UUID id, String code, String name, String status,
                            int position, int productCount,
                            List<CategoryNodeView> children) {}

    /**
     * @param liveInStore whether this product is published in the store the
     *        drill-down started from — the question the old flat list was
     *        answering, kept, but now asked only of products actually in this
     *        category rather than of every product on the platform.
     */
    record CategoryProductView(UUID id, String code, String name, String status,
                               String brandCode, int variantCount, boolean liveInStore) {}

    /**
     * One catalog as it reads in a list of all of them.
     *
     * <p>Carries {@code storeCodes} rather than a position: which storefronts
     * carry a catalog is the question a platform-wide list answers and a
     * per-store view cannot, while the order a catalog sits in only means
     * anything inside one store.
     *
     * @param storeCodes empty is a real and interesting answer — a catalog no
     *        store carries holds merchandise nothing can sell.
     */
    record CatalogSummary(UUID id, String code, String name, String status,
                          boolean defaultCatalog, int categoryCount, int productCount,
                          List<String> storeCodes) {}

    /** Every catalog on the platform, archived ones included. */
    List<CatalogSummary> allCatalogs();

    /** The catalogs a store carries, in the order the store lists them. */
    List<CatalogView> catalogsForStore(String storeCode);

    /**
     * The catalog's categories as a tree.
     *
     * <p>A root here is a category in this catalog with no parent inside it. The
     * qualifier matters: the shared "Sale" department is a root of the shared
     * catalog even on a platform where something in another catalog points at
     * it, because a tree drawn for one catalog should not sprout branches from
     * another.
     */
    List<CategoryNodeView> categoryTree(String catalogCode);

    /**
     * @param storeCode the store the drill-down started from, for
     *        {@link CategoryProductView#liveInStore}. Never widens the result —
     *        a product in the category is listed whether or not it is live.
     */
    List<CategoryProductView> productsInCategory(String categoryCode, String storeCode);
}
