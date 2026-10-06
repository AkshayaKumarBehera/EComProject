package com.fashion.commerce.search.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.pricing.api.PriceQuery;
import com.fashion.commerce.pricing.api.PriceRange;
import com.fashion.commerce.pricing.api.PriceRangeService;
import com.fashion.commerce.search.api.SearchHit;
import com.fashion.commerce.search.api.SearchQuery;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/**
 * The live price of a result, whichever engine found it.
 *
 * <p>Search documents own discovery fields, not the authoritative selling
 * amount. Resolve that amount under the live market/currency before a hit
 * leaves the service; an unpriced hit is not sellable in this context.
 */
@Component
public class HitPricing {

    private final ProductQueryService products;
    private final PriceRangeService prices;

    HitPricing(ProductQueryService products, PriceRangeService prices) {
        this.products = products;
        this.prices = prices;
    }

    public Optional<SearchHit> priced(SearchHit hit, SearchQuery query) {
        PriceQuery template = new PriceQuery(null, hit.productId(), null, Set.of(),
            query.storeId(), query.marketId(), query.currency(), 1, Instant.now());
        return prices.rangeFor(template, products.sellableVariantIds(hit.code()))
            .map(range -> withPrice(hit, range));
    }

    private static SearchHit withPrice(SearchHit hit, PriceRange price) {
        return new SearchHit(hit.productId(), hit.code(), hit.name(), hit.brand(), hit.imageUrl(),
            hit.swatches(), price.from(), price.to(), price.highestMrp(), price.varies(),
            hit.rating(), hit.reviewCount(), hit.inStock());
    }
}
