package com.fashion.commerce.pricing.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PriceListAdminService {
    UUID create(PriceListCommand command, String actor);
    PriceListView update(UUID id, long expectedVersion, PriceListCommand command, String actor);
    PriceListView changeStatus(UUID id, long expectedVersion, String status, String actor);
    PriceListView get(UUID id);
    List<PriceListView> list();

    record PriceListView(UUID id, String code, String name, UUID storeId, UUID websiteMarketId,
                         UUID marketId, String currency,
                         String priceType, PromotionPolicy promotionPolicy, int priority,
                         boolean fxFallbackEnabled, Instant validFrom, Instant validTo,
                         String status, long version) {}
}
