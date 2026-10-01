package com.fashion.commerce.storefront.web;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.pricing.api.PriceQuery;
import com.fashion.commerce.pricing.api.PriceRange;
import com.fashion.commerce.pricing.api.PriceRangeService;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Batch price ranges for curated storefront surfaces such as the home page.
 *
 * <p>The client sends product codes, never amounts. Every result is resolved by
 * the same pricing domain used by PDP and cart, under the request's store,
 * market and currency. A product without an authored price in that context is
 * omitted rather than returning its INR number with a different symbol.
 */
@RestController
@RequestMapping("/storefront/v1/product-prices")
class ProductPriceController {

    private static final int MAX_CODES = 50;

    private final ProductQueryService products;
    private final PriceRangeService prices;
    private final StoreDirectory stores;

    ProductPriceController(ProductQueryService products, PriceRangeService prices,
                           StoreDirectory stores) {
        this.products = products;
        this.prices = prices;
        this.stores = stores;
    }

    @GetMapping
    Map<String, PriceRange> prices(@RequestParam("code") List<String> codes) {
        if (codes.size() > MAX_CODES) {
            throw BusinessException.badRequest("price.too_many_products",
                "At most " + MAX_CODES + " product prices may be requested at once");
        }

        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
        UUID marketId = CommerceContextHolder.find()
            .map(com.fashion.commerce.shared.context.CommerceContext::marketId).orElse(null);

        Map<String, PriceRange> result = new LinkedHashMap<>();
        codes.stream().map(String::trim).filter(code -> !code.isEmpty()).distinct().forEach(code -> {
            ProductSummary product = products.findByCodeInMarket(code, storeId, marketId).orElse(null);
            if (product == null) return;

            PriceQuery query = new PriceQuery(null, product.id(), null, Set.of(), storeId, marketId,
                context.currency().getCurrencyCode(), 1, Instant.now());
            prices.rangeFor(query, products.sellableVariantIds(code))
                .ifPresent(range -> result.put(code, range));
        });
        return result;
    }
}
