package com.fashion.commerce.pricing.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Bounded-query pricing for PLP/search/cart batches. */
public interface BulkPricingService {
    Map<UUID, ContextualPrice> resolvePrices(PricingContext context,
                                             Collection<PriceRequest> requests);
}
