package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.ExchangeRate;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "fx_rate")
public class FxRate extends BaseEntity {
    @Column(name = "base_currency", nullable = false, length = 3) private String baseCurrency;
    @Column(name = "target_currency", nullable = false, length = 3) private String targetCurrency;
    @Column(name = "rate", nullable = false, precision = 24, scale = 12) private BigDecimal rate;
    @Column(name = "provider", nullable = false, length = 80) private String provider;
    @Column(name = "rate_timestamp", nullable = false) private Instant rateTimestamp;
    @Column(name = "valid_from", nullable = false) private Instant validFrom;
    @Column(name = "valid_to") private Instant validTo;
    @Column(name = "status", nullable = false, length = 20) private String status = "ACTIVE";

    protected FxRate() {}

    public static FxRate create(String baseCurrency, String targetCurrency, BigDecimal rate,
                                String provider, Instant rateTimestamp, Instant validFrom,
                                Instant validTo) {
        if (baseCurrency == null || targetCurrency == null || baseCurrency.equalsIgnoreCase(targetCurrency)) {
            throw new IllegalArgumentException("FX currencies must be different");
        }
        if (rate == null || rate.signum() <= 0) throw new IllegalArgumentException("FX rate must be positive");
        if (validFrom == null) throw new IllegalArgumentException("validFrom is required");
        if (validTo != null && !validFrom.isBefore(validTo)) {
            throw new IllegalArgumentException("validFrom must be before validTo");
        }
        FxRate value = new FxRate();
        value.baseCurrency = baseCurrency.trim().toUpperCase(java.util.Locale.ROOT);
        value.targetCurrency = targetCurrency.trim().toUpperCase(java.util.Locale.ROOT);
        value.rate = rate;
        value.provider = provider == null || provider.isBlank() ? "MANUAL" : provider.trim();
        value.rateTimestamp = rateTimestamp == null ? Instant.now() : rateTimestamp;
        value.validFrom = validFrom;
        value.validTo = validTo;
        value.status = "ACTIVE";
        return value;
    }

    public void changeStatus(String requested) {
        String next = requested == null ? "" : requested.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("DRAFT", "ACTIVE", "INACTIVE", "EXPIRED", "ARCHIVED").contains(next)) {
            throw new IllegalArgumentException("Unsupported FX rate status: " + requested);
        }
        status = next;
    }

    public String getStatus() { return status; }

    public boolean isValidAt(Instant at) {
        return "ACTIVE".equals(status) && !at.isBefore(validFrom)
            && (validTo == null || at.isBefore(validTo));
    }

    public ExchangeRate view() {
        return new ExchangeRate(getId(), baseCurrency, targetCurrency, rate, provider,
            rateTimestamp, validFrom, validTo);
    }
}
