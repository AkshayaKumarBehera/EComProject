package com.fashion.commerce.catalog.api;

import java.util.Optional;

/**
 * Creates and edits a style. Distinct from {@link ProductPublishingService}
 * (which decides where a style is visible) and {@link AttributeService}
 * (which sets the EAV attributes a category's template calls for) — this is
 * the handful of fields every product has regardless of category: its name,
 * its copy, and the low-cardinality columns the schema promoted out of EAV.
 */
public interface ProductAdminService {

    /**
     * Everything a create or an edit sets in one call, because a product form
     * has one Save button, not five. {@code name} is required — every locale
     * row needs one — the rest may be left null.
     */
    record ProductDetails(String name, String summary, String description,
                          String gender, String ageGroup, boolean returnable) {}

    /** Everything an edit form pre-fills itself with — see {@link ProductAdminDetail}. */
    Optional<ProductAdminDetail> find(String code);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    ProductSummary create(String code, ProductDetails details);

    /** @throws com.fashion.commerce.shared.error.BusinessException if no product has this code */
    void update(String code, ProductDetails details);

    /**
     * DRAFT or PENDING_APPROVAL → ACTIVE.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if the product is already ACTIVE or ARCHIVED
     */
    void activate(String code);

    /** Any status → ARCHIVED. Unlike activation this is never refused — pulling a live style is always allowed. */
    void archive(String code);
}
