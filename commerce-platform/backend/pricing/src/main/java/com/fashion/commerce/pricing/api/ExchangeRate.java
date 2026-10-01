package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExchangeRate(UUID id, String baseCurrency, String targetCurrency,
                           BigDecimal rate, String provider, Instant rateTimestamp,
                           Instant validFrom, Instant validTo) {}
