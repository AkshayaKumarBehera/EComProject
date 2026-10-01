package com.fashion.commerce.pricing.api;

import java.util.Optional;

/** The authoritative transactional price entry point. */
public interface PricingService {
    Optional<ContextualPrice> resolvePrice(PricingContext context, PriceRequest request);
}
