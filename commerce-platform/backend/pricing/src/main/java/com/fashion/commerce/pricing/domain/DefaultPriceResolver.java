package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Currency;
import java.util.Optional;

/**
 * Resolution order, applied in sequence:
 *   1. filter to rows valid at the query instant
 *   2. filter out segment-targeted rows the customer does not belong to
 *   3. rank by specificity (SKU > style > group; segment- and store-targeted win)
 *   4. within equal specificity, prefer the higher qty-break (volume pricing)
 *   5. still tied -> cheapest wins, which is the customer-favourable tiebreak
 *
 * Step 5 matters: two rows of identical specificity is a data-entry mistake,
 * and resolving it in the shopper's favour is the only defensible default.
 */
@Service
class DefaultPriceResolver implements PriceResolver {

    private final PriceRowRepository repository;

    DefaultPriceResolver(PriceRowRepository repository) { this.repository = repository; }

    @Override
    @Transactional(readOnly = true)
    public Optional<ResolvedPrice> resolve(PriceQuery q) {
        Currency currency = Currency.getInstance(q.currency());

        return repository.findCandidates(q.variantId(), q.productId(), q.priceGroupId(),
                                         q.storeId(), q.marketId(), q.currency(), q.quantity()).stream()
            .filter(r -> r.isValidAt(q.at()))
            .filter(r -> r.getSegmentId() == null || q.segmentIds().contains(r.getSegmentId()))
            .max(Comparator
                .comparingInt(PriceRow::specificity)
                .thenComparingInt(PriceRow::getMinQty)
                .thenComparing(Comparator.comparing(PriceRow::getAmount).reversed()))
            .map(r -> ResolvedPrice.of(
                new Money(r.getAmount(), currency),
                r.getMrp() == null ? null : new Money(r.getMrp(), currency)));
    }
}
