package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.persistence.TaxRateRepository;
import com.fashion.commerce.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;

/**
 * Indian GST is threshold-based per item: apparel is taxed at a lower rate up to
 * ₹1,000 and a higher rate above it. Rows model this as (rate, minItemValue)
 * pairs; the applicable rate is the one with the HIGHEST threshold the item
 * value exceeds.
 *
 * Prices are stored gross (MRP-inclusive) for Indian B2C, so tax is extracted
 * from the gross rather than added to a net.
 */
@Service
class DefaultTaxCalculator implements TaxCalculator {

    private final TaxRateRepository rates;

    DefaultTaxCalculator(TaxRateRepository rates) { this.rates = rates; }

    @Override
    @Transactional(readOnly = true)
    public TaxBreakdown onGrossLine(UUID taxClassId, Money lineTotal, Instant at) {
        BigDecimal rate = rates.findByTaxClassId(taxClassId).stream()
            .filter(r -> r.appliesTo(lineTotal.amount(), at))
            .max(Comparator.comparing(TaxRate::getMinItemValue))
            .map(TaxRate::getRate)
            .orElse(BigDecimal.ZERO);

        // gross = net * (1 + rate)  =>  net = gross / (1 + rate)
        BigDecimal net = lineTotal.amount()
            .divide(BigDecimal.ONE.add(rate), 4, RoundingMode.HALF_UP);
        Money netMoney = new Money(net, lineTotal.currency());
        return new TaxBreakdown(netMoney, lineTotal.minus(netMoney), lineTotal, rate);
    }
}
