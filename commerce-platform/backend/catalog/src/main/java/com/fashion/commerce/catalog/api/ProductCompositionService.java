package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.UUID;

/**
 * What a product is made of, for the screen that edits one.
 *
 * <p>Every one of these had a write endpoint and no read. That is why editing a
 * product's categories or cross-references lived on a separate tools page:
 * without a way to show what a product already had, the only thing a screen
 * could offer was a box to type another one into, and an operator could not see
 * what they were changing.
 *
 * <p>Admin reads, so drafts and archived products answer. The storefront's own
 * product endpoint deliberately 404s for those, which is correct for a shopper
 * and useless for the person preparing the product.
 */
public interface ProductCompositionService {

    /**
     * @param catalogCode the catalog the category belongs to. Carried here
     *        because it is the only honest way to say which catalog a product is
     *        in: a product has no catalog of its own, it is in one by virtue of
     *        its categories.
     */
    record ProductCategoryView(UUID id, String code, String name, String status,
                               String catalogCode, String catalogName) {}

    /**
     * @param referenceType SIMILAR, ACCESSORY, and so on — the kind of
     *        relationship, which is what makes a cross-reference mean anything.
     */
    record ProductReferenceView(UUID targetId, String targetCode, String targetName,
                                String targetStatus, String referenceType, int position) {}

    /** The categories this product sits in, with the catalog each belongs to. */
    List<ProductCategoryView> categoriesOf(String productCode);

    /** Every cross-reference out of this product, of any type. */
    List<ProductReferenceView> referencesOf(String productCode);
}
