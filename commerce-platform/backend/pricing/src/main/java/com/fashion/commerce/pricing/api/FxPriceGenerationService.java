package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface FxPriceGenerationService {
    Preview preview(UUID sourcePriceEntryId, UUID targetPriceListId, Instant at);
    UUID generate(UUID sourcePriceEntryId, UUID targetPriceListId, Instant at,
                  boolean replaceExistingFxDerived);

    record Preview(UUID sourcePriceEntryId, UUID targetPriceListId, String baseCurrency,
                   String targetCurrency, UUID fxRateId, BigDecimal fxRate,
                   BigDecimal sourcePrice, BigDecimal rawConvertedPrice,
                   BigDecimal currencyRoundedPrice, BigDecimal suggestedPrice,
                   String roundingRule, BigDecimal existingPrice,
                   PriceSource existingSource, boolean protectedManualPrice) {}
}
