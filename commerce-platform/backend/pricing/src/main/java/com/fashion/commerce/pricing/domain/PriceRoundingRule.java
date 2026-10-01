package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Entity
@Table(name = "price_rounding_rule")
public class PriceRoundingRule extends BaseEntity {
    @Column(name = "code", nullable = false, unique = true, length = 80) private String code;
    @Column(name = "currency", length = 3) private String currency;
    @Column(name = "market_id") private UUID marketId;
    @Column(name = "strategy", nullable = false, length = 30) private String strategy;
    @Column(name = "rounding_mode", nullable = false, length = 30) private String roundingMode;
    @Column(name = "decimal_places", nullable = false) private short decimalPlaces;
    @Column(name = "ending_value", precision = 10, scale = 6) private BigDecimal endingValue;
    @Column(name = "priority", nullable = false) private int priority;
    @Column(name = "status", nullable = false, length = 20) private String status;

    protected PriceRoundingRule() {}

    public static PriceRoundingRule create(String code, String currency, UUID marketId,
                                           String strategy, String roundingMode,
                                           int decimalPlaces, BigDecimal endingValue,
                                           int priority) {
        if (code == null || code.isBlank()) throw new IllegalArgumentException("code is required");
        if (decimalPlaces < 0 || decimalPlaces > 6) throw new IllegalArgumentException("decimalPlaces must be 0..6");
        String normalizedStrategy = strategy == null ? "NORMAL_DECIMAL"
            : strategy.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("NORMAL_DECIMAL", "WHOLE_NUMBER", "END_99", "END_95", "CUSTOM")
                .contains(normalizedStrategy)) {
            throw new IllegalArgumentException("Unsupported rounding strategy: " + strategy);
        }
        PriceRoundingRule value = new PriceRoundingRule();
        value.code = code.trim().toUpperCase(java.util.Locale.ROOT);
        value.currency = currency == null || currency.isBlank() ? null
            : currency.trim().toUpperCase(java.util.Locale.ROOT);
        value.marketId = marketId;
        value.strategy = normalizedStrategy;
        value.roundingMode = roundingMode == null || roundingMode.isBlank() ? "HALF_UP"
            : RoundingMode.valueOf(roundingMode.trim().toUpperCase(java.util.Locale.ROOT)).name();
        value.decimalPlaces = (short) decimalPlaces;
        value.endingValue = endingValue;
        value.priority = priority;
        value.status = "ACTIVE";
        return value;
    }

    public void changeStatus(String requested) {
        String next = requested == null ? "" : requested.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("DRAFT", "ACTIVE", "INACTIVE", "ARCHIVED").contains(next)) {
            throw new IllegalArgumentException("Unsupported rounding rule status: " + requested);
        }
        status = next;
    }

    public String getCurrency() { return currency; }
    public UUID getMarketId() { return marketId; }
    public String getStatus() { return status; }

    boolean applies(String requestedCurrency, UUID requestedMarket) {
        return "ACTIVE".equals(status)
            && (currency == null || currency.equalsIgnoreCase(requestedCurrency))
            && (marketId == null || marketId.equals(requestedMarket));
    }

    int specificity() { return (marketId == null ? 0 : 2) + (currency == null ? 0 : 1); }
    String code() { return code; }
    String strategy() { return strategy; }
    RoundingMode mode() { return RoundingMode.valueOf(roundingMode); }
    int decimalPlaces() { return decimalPlaces; }
    BigDecimal endingValue() { return endingValue; }
    int priority() { return priority; }
}
