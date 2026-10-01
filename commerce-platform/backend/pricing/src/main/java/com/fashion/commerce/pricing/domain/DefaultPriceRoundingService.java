package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.PriceRoundingService;
import com.fashion.commerce.pricing.persistence.CurrencyMetadataRepository;
import com.fashion.commerce.pricing.persistence.PriceRoundingRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.UUID;

@Service
class DefaultPriceRoundingService implements PriceRoundingService {
    private final PriceRoundingRuleRepository rules;
    private final CurrencyMetadataRepository currencies;

    DefaultPriceRoundingService(PriceRoundingRuleRepository rules,
                                CurrencyMetadataRepository currencies) {
        this.rules = rules;
        this.currencies = currencies;
    }

    @Override @Transactional(readOnly = true)
    public RoundedPrice round(BigDecimal rawAmount, String currency, UUID marketId) {
        if (rawAmount == null || rawAmount.signum() < 0) {
            throw new IllegalArgumentException("rawAmount must be non-negative");
        }
        int configuredDigits = currencies.displayDigits(currency)
            .orElseGet(() -> java.util.Currency.getInstance(currency).getDefaultFractionDigits());
        PriceRoundingRule rule = rules.findByStatus("ACTIVE").stream()
            .filter(candidate -> candidate.applies(currency, marketId))
            .max(Comparator.comparingInt(PriceRoundingRule::specificity)
                .thenComparingInt(PriceRoundingRule::priority))
            .orElse(null);

        int digits = rule == null ? configuredDigits : rule.decimalPlaces();
        RoundingMode mode = rule == null ? RoundingMode.HALF_UP : rule.mode();
        BigDecimal currencyRounded = rawAmount.setScale(configuredDigits, mode);
        if (rule == null || "NORMAL_DECIMAL".equals(rule.strategy())) {
            return new RoundedPrice(currencyRounded, rawAmount.setScale(digits, mode),
                rule == null ? "CURRENCY_DEFAULT" : rule.code());
        }
        if ("WHOLE_NUMBER".equals(rule.strategy())) {
            return new RoundedPrice(currencyRounded, rawAmount.setScale(0, mode), rule.code());
        }

        BigDecimal ending = switch (rule.strategy()) {
            case "END_99" -> new BigDecimal("0.99");
            case "END_95" -> new BigDecimal("0.95");
            case "CUSTOM" -> rule.endingValue();
            default -> throw new IllegalStateException("Unknown rounding strategy " + rule.strategy());
        };
        if (ending == null || ending.signum() < 0 || ending.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalStateException("Commercial ending must be between zero and one");
        }
        // The nearer of the two commercial endings around the raw amount.
        //
        // This used to take the smallest ending at or above the amount, so a
        // computed 100.00 became 100.99 — which defeats the point of ending in
        // .99, since 100.99 does not read as cheaper than 100. Nearest keeps the
        // charm price close to the figure that was actually calculated.
        BigDecimal lower = rawAmount.subtract(ending).setScale(0, RoundingMode.FLOOR).add(ending);
        BigDecimal upper = lower.add(BigDecimal.ONE);

        // An amount below the ending itself has no non-negative lower candidate:
        // with a 0.99 ending, 0.10 would otherwise round to -0.01.
        BigDecimal candidate = lower.signum() < 0
            ? upper
            // Ties go to the lower ending, matching how the resolver settles
            // equal-specificity prices — in the shopper's favour.
            : rawAmount.subtract(lower).compareTo(upper.subtract(rawAmount)) <= 0 ? lower : upper;

        return new RoundedPrice(currencyRounded, candidate.setScale(digits, mode), rule.code());
    }
}
