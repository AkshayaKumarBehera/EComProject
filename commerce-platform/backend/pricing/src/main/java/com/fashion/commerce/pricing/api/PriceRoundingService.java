package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.util.UUID;

public interface PriceRoundingService {
    RoundedPrice round(BigDecimal rawAmount, String currency, UUID marketId);

    record RoundedPrice(BigDecimal currencyRounded, BigDecimal commerciallyRounded,
                        String ruleCode) {}
}
