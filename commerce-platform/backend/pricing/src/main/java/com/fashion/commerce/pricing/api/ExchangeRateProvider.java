package com.fashion.commerce.pricing.api;

import java.time.Instant;

/** Provider-neutral FX lookup used by price generation, never storefront display. */
public interface ExchangeRateProvider {
    ExchangeRate getRate(String baseCurrency, String targetCurrency, Instant at);
}
