package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.ExchangeRate;
import com.fashion.commerce.pricing.api.ExchangeRateProvider;
import com.fashion.commerce.pricing.persistence.FxRateRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

@Service
class DatabaseExchangeRateProvider implements ExchangeRateProvider {
    private final FxRateRepository rates;

    DatabaseExchangeRateProvider(FxRateRepository rates) { this.rates = rates; }

    @Override @Transactional(readOnly = true)
    public ExchangeRate getRate(String baseCurrency, String targetCurrency, Instant at) {
        String base = baseCurrency.trim().toUpperCase(Locale.ROOT);
        String target = targetCurrency.trim().toUpperCase(Locale.ROOT);
        return rates.applicable(base, target, at == null ? Instant.now() : at).stream()
            .findFirst().map(FxRate::view)
            .orElseThrow(() -> BusinessException.unprocessable("fx.rate_unavailable",
                "No active FX rate is available for %s to %s".formatted(base, target)));
    }
}
