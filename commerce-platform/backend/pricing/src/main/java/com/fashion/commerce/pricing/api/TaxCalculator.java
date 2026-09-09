package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.money.Money;

import java.time.Instant;
import java.util.UUID;

public interface TaxCalculator {
    /** Tax on a gross (MRP-inclusive) line, the Indian B2C default. */
    TaxBreakdown onGrossLine(UUID taxClassId, Money lineTotal, Instant at);
}
