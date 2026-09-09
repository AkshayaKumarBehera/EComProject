package com.fashion.commerce.pricing.api;

import java.util.Optional;

/** Published contract. Cart, promotion and search all resolve prices through this. */
public interface PriceResolver {
    Optional<ResolvedPrice> resolve(PriceQuery query);
}
