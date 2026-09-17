package com.fashion.commerce.marketplace.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Future offer boundary. Checkout will select an offer only once its pricing,
 * inventory allocation, tax, cancellation, and settlement policies are ready.
 */
public interface SellerOfferCatalog {

    List<SellerOffer> offersFor(UUID variantId, UUID storeId);

    record SellerOffer(UUID id, UUID sellerId, UUID variantId, UUID storeId,
                       String currency, BigDecimal salePrice, String status) {}
}
