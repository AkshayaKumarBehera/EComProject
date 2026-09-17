package com.fashion.commerce.marketplace.api;

import java.util.Optional;
import java.util.UUID;

/** Future seller boundary; a seller is deliberately not a product brand. */
public interface SellerDirectory {

    Optional<SellerRef> findByCode(String sellerCode);

    record SellerRef(UUID id, String code, String legalName, String status) {}
}
