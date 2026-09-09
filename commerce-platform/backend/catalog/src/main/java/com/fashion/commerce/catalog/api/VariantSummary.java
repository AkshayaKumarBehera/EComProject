package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * What other modules need to know about a SKU: enough to price it, tax it and
 * snapshot it onto an order line. Deliberately not the entity.
 */
public record VariantSummary(UUID id, UUID productId, String sku,
                             String productCode, String productName,
                             UUID taxClassId, String status) {

    public boolean isSellable() { return "ACTIVE".equals(status); }
}
