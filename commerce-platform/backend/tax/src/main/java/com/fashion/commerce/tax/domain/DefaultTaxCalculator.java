package com.fashion.commerce.tax.domain;

import com.fashion.commerce.tax.api.*;
import com.fashion.commerce.tax.persistence.TaxRateRepository;
import com.fashion.commerce.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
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
    public TaxBreakdown onGrossLine(UUID taxClassId, Money lineTotal, Destination destination,
                                    Instant at) {
        return onGrossLine(taxClassId, lineTotal, destination, at, null);
    }

    @Override
    @Transactional(readOnly = true)
    public TaxBreakdown onGrossLine(UUID taxClassId, Money lineTotal, Destination destination,
                                    Instant at, UUID storeId) {
        List<TaxRate> forDestination = rates.findByTaxClassId(taxClassId).stream()
            .filter(r -> r.getStoreId() == null || r.getStoreId().equals(storeId))
            .filter(r -> matchesDestination(r, destination))
            .toList();
        // If this store has its own rates for this class and country, they are
        // the whole schedule there. Otherwise the platform's are. Never a mix.
        boolean storeOwns = storeId != null
            && forDestination.stream().anyMatch(r -> storeId.equals(r.getStoreId()));
        BigDecimal rate = forDestination.stream()
            .filter(r -> storeOwns ? storeId.equals(r.getStoreId()) : r.getStoreId() == null)
            .filter(r -> r.appliesTo(lineTotal.amount(), at))
            // Destination specificity first, then the quantity break. A
            // state-specific rate must beat a country-wide one for the same
            // value band, or a state rate would only ever apply by accident of
            // which row happened to have the higher threshold.
            .max(Comparator.<TaxRate>comparingInt(DefaultTaxCalculator::specificity)
                .thenComparing(TaxRate::getMinItemValue))
            .map(TaxRate::getRate)
            .orElse(BigDecimal.ZERO);

        // gross = net * (1 + rate)  =>  net = gross / (1 + rate)
        BigDecimal net = lineTotal.amount()
            .divide(BigDecimal.ONE.add(rate), 4, RoundingMode.HALF_UP);
        Money netMoney = new Money(net, lineTotal.currency());
        return new TaxBreakdown(netMoney, lineTotal.minus(netMoney), lineTotal, rate);
    }

    /**
     * Whether this rate applies to where the parcel is going.
     *
     * <h2>Unknown is not a wildcard</h2>
     *
     * This used to answer {@code true} for an unknown destination, which made
     * <em>every</em> country's and every region's rate a candidate — and the
     * specificity comparator below then picked the most specific of them. A cart
     * with no address could therefore be taxed at one Indian state's rate, or at
     * another country's, decided by whichever row happened to be most specific.
     * Deterministic-looking, arbitrary in fact, and wrong in a way nobody sees
     * until the filing.
     *
     * <p>The rules, in order:
     *
     * <ul>
     *   <li><b>No country known</b> — nothing matches. The caller has already
     *       fallen back to the market's own country by this point, so reaching
     *       here means a cart with neither an address nor a market, and no rate
     *       can be claimed to apply. Resolves to zero, which is visible, rather
     *       than to a rate from somewhere unrelated, which is not.</li>
     *   <li><b>Country known, region unknown</b> — country-wide rates only. A
     *       state rate must not be applied to an address that has not named
     *       that state.</li>
     *   <li><b>Country and region known</b> — the region's own rate, or the
     *       country-wide one. Specificity below prefers the region's.</li>
     * </ul>
     */
    private static boolean matchesDestination(TaxRate rate, Destination destination) {
        if (destination == null || !destination.isKnown()) return false;
        if (!rate.getCountry().equalsIgnoreCase(destination.country())) return false;
        if (rate.getRegion() == null) return true;   // country-wide: always applicable
        // A region-specific rate needs the address to name that region.
        return destination.region() != null
            && rate.getRegion().equalsIgnoreCase(destination.region());
    }

    private static int specificity(TaxRate rate) {
        return rate.getRegion() == null ? 0 : 1;
    }
}
