package com.fashion.commerce.catalog.api;

import java.util.List;

public interface ProductReferenceService {

    /** Reference types: CROSS_SELL, UP_SELL, SIMILAR, COMPLETE_THE_LOOK, ACCESSORY. */
    void link(String sourceCode, String targetCode, String referenceType, int position);

    void unlink(String sourceCode, String targetCode, String referenceType);

    /** Active references only, in merchandiser-defined order. */
    List<ProductSummary> referencesOf(String sourceCode, String referenceType);
}
