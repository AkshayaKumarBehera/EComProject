package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.money.Money;

import java.math.BigDecimal;

/**
 * The style-level price summary behind "from ₹1,299".
 *
 * <p>A style whose sizes are priced differently — common when XXL carries a
 * fabric surcharge, or when one colourway is on promotion — must not advertise a
 * single price, because the listing price then disagrees with the PDP and the
 * customer notices at exactly the wrong moment.
 *
 * <p>Plain amounts plus one currency, rather than nested {@code Money} objects.
 * {@code Money} serialises as {@code {amount, currency, negative}} — including a
 * {@code negative} flag no client asked for — and the listing endpoint already
 * returns bare decimals. Two price shapes from one API is the kind of
 * inconsistency every consumer then works around differently.
 */
public record PriceRange(BigDecimal from, BigDecimal to, BigDecimal highestMrp,
                         String currency, boolean varies) {

    public static PriceRange of(Money low, Money high, Money highestMrp) {
        return new PriceRange(low.amount(), high.amount(),
            highestMrp == null ? null : highestMrp.amount(),
            low.currency().getCurrencyCode(),
            low.compareTo(high) != 0);
    }
}
