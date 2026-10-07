package com.fashion.commerce.search.domain;

import com.fashion.commerce.pricing.api.ContextualPrice;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

/**
 * A product's price range in one website market and currency, as indexed.
 *
 * <p>The same figures {@code search_price_projection} holds, computed once per
 * build so a cluster document carries exactly what PostgreSQL filters and
 * sorts on — two engines disagreeing about a price band would be two different
 * shops.
 */
public record MarketPrice(UUID websiteMarketId, UUID marketId, String currency,
                          BigDecimal priceFrom, BigDecimal priceTo, BigDecimal highestMrp) {

    /** Empty when nothing resolved: an unpriced product is not sellable in that market. */
    public static Optional<MarketPrice> of(UUID websiteMarketId, UUID marketId, String currency,
                                           Collection<ContextualPrice> prices) {
        if (prices == null || prices.isEmpty()) return Optional.empty();
        BigDecimal from = prices.stream().map(p -> p.sellingPrice().amount())
            .min(Comparator.naturalOrder()).orElseThrow();
        BigDecimal to = prices.stream().map(p -> p.sellingPrice().amount())
            .max(Comparator.naturalOrder()).orElseThrow();
        BigDecimal mrp = prices.stream().map(p -> p.listPrice().amount())
            .max(Comparator.naturalOrder()).orElse(null);
        return Optional.of(new MarketPrice(websiteMarketId, marketId, currency, from, to, mrp));
    }
}
