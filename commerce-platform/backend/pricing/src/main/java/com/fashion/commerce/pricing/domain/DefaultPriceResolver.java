package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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

    private final PricingService pricing;

    DefaultPriceResolver(PricingService pricing) { this.pricing = pricing; }

    @Override
    public Optional<ResolvedPrice> resolve(PriceQuery q) {
        PricingContext context = new PricingContext(q.storeId(), null, null, q.marketId(),
            null, q.currency(), null, null, CustomerPriceType.B2C, q.segmentIds(),
            null, java.util.Set.of(), null, q.at(), false);
        PriceRequest request = new PriceRequest(q.variantId(), q.productId(), q.priceGroupId(),
            BigDecimal.valueOf(q.quantity()));
        return pricing.resolvePrice(context, request)
            .map(price -> ResolvedPrice.of(price.sellingPrice(), price.listPrice()));
    }
}
