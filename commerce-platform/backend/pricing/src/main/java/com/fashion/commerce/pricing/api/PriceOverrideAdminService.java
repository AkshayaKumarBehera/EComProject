package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Writes to the sparse negotiated-exception model. */
public interface PriceOverrideAdminService {
    UUID create(PriceOverrideCommand command, String actor);
    OverrideView update(UUID id, long expectedVersion, PriceOverrideCommand command, String actor);
    OverrideView changeStatus(UUID id, long expectedVersion, String status, String actor);
    OverrideView get(UUID id);
    List<OverrideView> forParty(RuleScopeType scopeType, UUID partyId);
    List<OverrideView> forSku(UUID skuId);

    record OverrideView(UUID id, RuleScopeType scopeType, UUID partyId, UUID skuId,
                        String currencyCode, BigDecimal fixedPrice, BigDecimal listPrice,
                        Integer minQuantity, Integer maxQuantity, String reason, int priority,
                        Instant validFrom, Instant validTo, String status, long version) {}
}
