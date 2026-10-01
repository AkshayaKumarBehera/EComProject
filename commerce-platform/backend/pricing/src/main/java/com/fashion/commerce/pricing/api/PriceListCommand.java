package com.fashion.commerce.pricing.api;

import java.time.Instant;
import java.util.UUID;

/**
 * A shared commercial price scope.
 *
 * <p>Customer, organization, contract and customer-group fields were removed in
 * V60. A Price List says what a thing costs in a place; who is buying is a
 * {@link PriceRuleCommand} or a {@link PriceOverrideCommand}. Keeping both
 * would give one commercial fact two homes, and no way to say which was meant.
 */
public record PriceListCommand(
    String code,
    String name,
    UUID storeId,
    UUID websiteMarketId,
    UUID marketId,
    String currency,
    String priceType,
    PromotionPolicy promotionPolicy,
    int priority,
    boolean fxFallbackEnabled,
    Instant validFrom,
    Instant validTo
) {}
