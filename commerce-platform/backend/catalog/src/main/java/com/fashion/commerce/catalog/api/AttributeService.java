package com.fashion.commerce.catalog.api;

import java.util.List;

/** Published contract for the Tier-3 descriptive attribute layer. */
public interface AttributeService {

    /** Replaces every existing value of this attribute on the product. */
    void setValue(String productCode, String attributeCode, AttributeValue value);

    /** Localized form. Required when the attribute is declared localized, rejected when it is not. */
    void setValue(String productCode, String attributeCode, String locale, AttributeValue value);

    /** Appends a value. Rejected unless the attribute is declared multi-valued. */
    void addValue(String productCode, String attributeCode, AttributeValue value);

    List<ProductAttribute> valuesFor(String productCode, String locale);

    /**
     * The attributes this category asks for, including those inherited from every
     * ancestor. Merchandising UIs render this; validation consumes it.
     */
    List<AttributeRequirement> templateFor(String categoryCode);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException listing every
     *         mandatory attribute the product is missing, rather than failing on
     *         the first — a merchandiser fixing one field at a time is the reason
     *         catalogue onboarding stalls.
     */
    void validate(String productCode);
}
