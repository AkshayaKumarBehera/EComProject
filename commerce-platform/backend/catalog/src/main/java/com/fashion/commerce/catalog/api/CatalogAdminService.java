package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * Writes to the catalog structure: the catalogs themselves, which stores carry
 * them, and which catalog a category belongs to.
 *
 * <p>Separate from {@link CatalogStructureService}, which only reads. These are
 * the operations that were missing after the entity was introduced — without
 * them a new catalog could only be created in SQL, and a category could only be
 * moved out of the default one the same way.
 */
public interface CatalogAdminService {

    UUID create(String code, String name);

    void rename(String code, String name);

    /**
     * Archives a catalog.
     *
     * <p>Refused while a store still carries it, and refused for the default
     * catalog. Both would be destructive in ways that are hard to see: the first
     * takes merchandise off a live storefront, the second leaves every category
     * created without a named catalog with nowhere to go.
     */
    void archive(String code);

    /**
     * Makes this the catalog a category lands in when its creator names none.
     *
     * <p>Exactly one catalog holds this at a time, enforced by a partial unique
     * index. The previous default is cleared in the same transaction.
     */
    void setDefault(String code);

    /**
     * Adds a catalog to a store's list, at the end of it.
     *
     * <p>Appending rather than asking for a position: order within a store is a
     * merchandising decision made by looking at the list, not something to guess
     * at while adding.
     */
    void assignToStore(String catalogCode, String storeCode);

    void removeFromStore(String catalogCode, String storeCode);

    /**
     * Moves one category into another catalog.
     *
     * <p>The named category only — its children keep the catalog they are in.
     * That is deliberate. The taxonomy is a DAG, so a child can be reached from
     * more than one parent: "Festive" hangs under both Men and Women, and moving
     * Women with its descendants would drag Festive out from under Men as a side
     * effect nobody asked for. Moving one at a time is predictable; the screen
     * says how many children are left behind so the rest is not a surprise.
     */
    void moveCategory(String categoryCode, String catalogCode);
}
