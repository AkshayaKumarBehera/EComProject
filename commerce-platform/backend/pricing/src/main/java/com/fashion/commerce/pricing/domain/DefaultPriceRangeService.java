package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultPriceRangeService implements PriceRangeService {

    private final PriceResolver resolver;

    DefaultPriceRangeService(PriceResolver resolver) { this.resolver = resolver; }

    @Override
    @Transactional(readOnly = true)
    public Optional<PriceRange> rangeFor(PriceQuery template, Collection<UUID> variantIds) {
        // Resolving per variant rather than running a MIN() over price_row is not
        // wasteful indirection: the cheapest ROW is often not the cheapest
        // resolvable price, because specificity, segment membership and date
        // windows all decide which row a given SKU actually gets. A MIN() would
        // happily advertise a price no customer can be charged.
        List<ResolvedPrice> resolved = (variantIds == null || variantIds.isEmpty())
            ? resolver.resolve(template).map(List::of).orElseGet(List::of)
            : variantIds.stream()
                .map(id -> resolver.resolve(template.withVariant(id)))
                .flatMap(Optional::stream)
                .toList();

        if (resolved.isEmpty()) return Optional.empty();

        Money low  = resolved.stream().map(ResolvedPrice::amount).min(Money::compareTo).orElseThrow();
        Money high = resolved.stream().map(ResolvedPrice::amount).max(Money::compareTo).orElseThrow();

        // The strike-through shown next to "from ₹X" is the highest MRP in the
        // style, so the saving reads against the same reference the customer sees
        // on the most expensive SKU rather than an arbitrary one.
        Money mrp = resolved.stream()
            .map(ResolvedPrice::mrp).filter(Objects::nonNull)
            .max(Money::compareTo).orElse(null);

        return Optional.of(PriceRange.of(low, high, mrp));
    }
}
