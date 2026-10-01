package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.UUID;

/**
 * Editorial control over one storefront's departments.
 *
 * <p>Navigation derives itself from what a store sells, and for stocked
 * departments that is the right answer — publishing a product is the same act
 * as putting its department in the menu. Derivation cannot tell two <em>empty</em>
 * departments apart though: "New in" and "Sale" look identical to any rule
 * reading the catalogue, and which of them an electronics site wants is a
 * decision rather than a fact.
 *
 * <p>So this records decisions, one category and one store at a time, and
 * everything without a decision keeps deriving.
 */
public interface CategoryNavigationService {

    /** Forces it into this store's menu, however little of it sells here. */
    void show(String categoryCode, UUID storeId, String actor);

    /** Keeps it out of this store's menu, however well it sells here. */
    void hide(String categoryCode, UUID storeId, String actor);

    /**
     * Drops the decision and lets the category derive again.
     *
     * <p>Distinct from {@link #show}: deriving may well end up hiding it. An
     * operator who wants "back to normal" means this, and would be surprised to
     * find "show" had pinned a foreign department into their menu for good.
     */
    void derive(String categoryCode, UUID storeId);

    /** Every decision recorded for one store — what a merchandiser reviews. */
    List<NavigationOverride> overridesFor(UUID storeId);

    /**
     * Every category and where it stands in this store's menu.
     *
     * <p>What a screen needs, rather than the decisions alone: the categories
     * that are <em>out</em> of the menu are the point of such a screen, and each
     * one has to say whether it is out because somebody decided so or because
     * the catalogue implies it.
     */
    List<NavigationStanding> standingFor(UUID storeId, String locale);

    record NavigationOverride(UUID categoryId, String categoryCode, boolean visible,
                              String updatedBy) {}

    /**
     * @param decided null when nobody has chosen and the category is deriving.
     * @param visible what the storefront renders, decision applied.
     */
    record NavigationStanding(UUID categoryId, String categoryCode, String name,
                              boolean visible, Boolean decided) {}
}
