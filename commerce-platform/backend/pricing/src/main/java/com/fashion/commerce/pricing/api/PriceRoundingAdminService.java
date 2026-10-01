package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PriceRoundingAdminService {
    RuleView create(RuleCommand command);
    RuleView changeStatus(UUID id, long expectedVersion, String status);
    List<RuleView> list();

    record RuleCommand(String code, String currency, UUID marketId, String strategy,
                       String roundingMode, int decimalPlaces, BigDecimal endingValue,
                       int priority) {}
    record RuleView(UUID id, String code, String currency, UUID marketId, String strategy,
                    String roundingMode, int decimalPlaces, BigDecimal endingValue,
                    int priority, String status, long version) {}
}
