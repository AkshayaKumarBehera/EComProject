package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Published contract for the merchandising hierarchy. */
public interface CategoryService {

    UUID create(String code);

    /**
     * @param catalogCode the catalog the category belongs to; null for the
     *        default. A category belongs to exactly one catalog and cannot exist
     *        outside one, so this is the only choice the caller has to make.
     */
    UUID create(String code, String catalogCode);

    /** Sets this locale's name and description. The admin surface edits one locale today; see {@link ProductAdminService}. */
    void rename(String code, String name, String description);

    /** Never refused — pulling a category from the menu is always allowed, unlike activating a product. */
    void archive(String code);

    /** Every category, any status, for the admin tree — see {@link CategoryAdminView}. */
    List<CategoryAdminView> listAll();

    /**
     * Adds {@code parentCode} above {@code childCode}.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if the link would
     *         create a cycle — i.e. the proposed parent is already a descendant of
     *         the child. A cycle makes every recursive navigation query unbounded,
     *         so it is rejected at write time rather than defended against on read.
     */
    void addParent(String childCode, String parentCode);

    void removeParent(String childCode, String parentCode);

    /**
     * Sets the order of the departments — the roots of the menu.
     *
     * <p>Takes the whole list rather than one category and a number. Ordering is
     * a property of the sequence, not of any member of it: positions handed out
     * one at a time collide, leave gaps, and let two categories claim the same
     * slot, and the result is decided by whatever the tiebreak happens to be.
     *
     * <p>The list must name every department. A partial list would silently
     * leave the unnamed ones wherever they were, interleaved with the new order
     * in a way nobody asked for.
     */
    void orderDepartments(List<String> codes);

    /**
     * Sets the order of one parent's children.
     *
     * <p>Scoped to the parent because the position lives on the edge: the same
     * category can sit first under "Festive" and fourth under "Women", and
     * reordering one must not disturb the other.
     */
    void orderChildren(String parentCode, List<String> childCodes);


    /** The category and everything beneath it. Used to scope a listing page. */
    Set<UUID> descendantsOf(String code);

    /** The category and everything above it. Used to inherit attribute templates. */
    Set<UUID> ancestorsOf(String code);

    void assignProduct(String productCode, String categoryCode);

    /**
     * Products in this category, optionally including subcategories.
     * A product reachable by several paths is returned once.
     */
    List<ProductSummary> productsIn(String categoryCode, boolean includeSubcategories);
}
