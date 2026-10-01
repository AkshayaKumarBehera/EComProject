package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface FxRateAdminService {
    FxRateView create(FxRateCommand command);
    FxRateView changeStatus(UUID id, long expectedVersion, String status);
    List<FxRateView> list();

    record FxRateCommand(String baseCurrency, String targetCurrency, BigDecimal rate,
                         String provider, Instant rateTimestamp, Instant validFrom,
                         Instant validTo) {}
    record FxRateView(UUID id, String baseCurrency, String targetCurrency, BigDecimal rate,
                      String provider, Instant rateTimestamp, Instant validFrom,
                      Instant validTo, String status, long version) {}
}
