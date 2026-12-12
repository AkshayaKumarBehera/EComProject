package com.fashion.commerce.storefront.graphql;

import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.api.ProductFilter;
import com.fashion.commerce.catalog.api.ProductListingService;
import com.fashion.commerce.catalog.api.ProductPage;
import com.fashion.commerce.review.api.RatingSummary;
import com.fashion.commerce.sales.api.CartContext;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.sales.api.StorefrontCartAccess;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.search.api.SearchQuery;
import com.fashion.commerce.search.api.SearchResult;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.storefront.web.ProductDetailView;
import com.fashion.commerce.storefront.web.StorefrontProductDetails;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The storefront GraphQL API: the same reads and cart writes as the REST API,
 * shaped so a client asks for exactly the fields it needs in one round trip.
 *
 * <p>Every operation delegates to the service the REST endpoint uses, so a price,
 * a stock figure or a cart rule cannot differ between the two. Cart access goes
 * through the same {@link StorefrontCartAccess} guard as REST, and there is
 * deliberately no order or payment mutation: an agent may fill a cart, but a
 * person completes checkout.
 */
@Controller
class StorefrontGraphQlController {

    private final StorefrontProductDetails productDetails;
    private final ProductListingService listings;
    private final ProductSearchService search;
    private final CartService carts;
    private final StorefrontCartAccess cartAccess;
    private final StoreDirectory stores;

    StorefrontGraphQlController(StorefrontProductDetails productDetails, ProductListingService listings,
                                ProductSearchService search, CartService carts,
                                StorefrontCartAccess cartAccess, StoreDirectory stores) {
        this.productDetails = productDetails;
        this.listings = listings;
        this.search = search;
        this.carts = carts;
        this.cartAccess = cartAccess;
        this.stores = stores;
    }

    // ------------------------------------------------------------------ queries

    @QueryMapping
    ProductDetailView product(@Argument String code, @Argument UUID variantId) {
        StoreContextHolder.require();
        return productDetails.detail(code, variantId, "zoom");
    }

    @QueryMapping
    ProductPage categoryProducts(@Argument String category, @Argument String sort,
                                 @Argument int page, @Argument int size,
                                 @Argument Double priceMin, @Argument Double priceMax,
                                 @Argument Integer minDiscountPercent,
                                 @Argument List<AttributeFilter> filters) {
        StoreContext context = StoreContextHolder.require();
        ProductFilter filter = new ProductFilter(attributes(filters), decimal(priceMin),
            decimal(priceMax), minDiscountPercent);
        return listings.inCategoryForMarket(category, storeId(context), marketId(),
            context.currency().getCurrencyCode(), context.locale().toLanguageTag(),
            filter, sort, page, pageSize(size));
    }

    @QueryMapping
    SearchResult search(@Argument String text, @Argument String category,
                        @Argument Double priceMin, @Argument Double priceMax,
                        @Argument Boolean inStockOnly, @Argument Integer minDiscountPercent,
                        @Argument List<AttributeFilter> filters, @Argument String sort,
                        @Argument int page, @Argument int size) {
        StoreContext context = StoreContextHolder.require();
        UUID websiteMarketId = CommerceContextHolder.find()
            .map(CommerceContext::websiteMarketId).orElse(null);
        return search.search(new SearchQuery(storeId(context), marketId(), websiteMarketId,
            context.currency().getCurrencyCode(), text, category, attributes(filters),
            decimal(priceMin), decimal(priceMax), minDiscountPercent, inStockOnly, sort, page,
            pageSize(size)));
    }

    @QueryMapping
    CartView cart(@Argument UUID id) {
        cartAccess.require(id);
        return carts.get(id);
    }

    // ---------------------------------------------------------------- mutations

    @MutationMapping
    CartView createCart() {
        StoreContext context = StoreContextHolder.require();
        return carts.create(storeId(context), context.currency().getCurrencyCode(),
            context.locale().toLanguageTag(),
            CommerceContextHolder.find().map(CartContext::from).orElse(CartContext.NONE));
    }

    @MutationMapping
    CartView addToCart(@Argument UUID cartId, @Argument UUID variantId, @Argument int quantity) {
        cartAccess.require(cartId);
        return carts.addEntry(cartId, variantId, quantity);
    }

    @MutationMapping
    CartView updateCartQuantity(@Argument UUID cartId, @Argument UUID variantId, @Argument int quantity) {
        cartAccess.require(cartId);
        return carts.updateQuantity(cartId, variantId, quantity);
    }

    @MutationMapping
    CartView removeFromCart(@Argument UUID cartId, @Argument UUID variantId) {
        cartAccess.require(cartId);
        return carts.removeEntry(cartId, variantId);
    }

    // ------------------------------------------------------------ field mapping

    /** A SKU's options as name/value pairs: GraphQL has no map type. */
    @SchemaMapping(typeName = "Variant", field = "options")
    List<OptionValue> options(ProductDetailView.SellableVariant variant) {
        return variant.axes() == null ? List.of() : variant.axes().entrySet().stream()
            .map(e -> new OptionValue(e.getKey(), e.getValue())).toList();
    }

    record OptionValue(String name, String value) {}

    @SchemaMapping(typeName = "Image", field = "variantUrls")
    List<SizedUrl> variantUrls(MediaView image) {
        return image.variantUrls() == null ? List.of() : image.variantUrls().entrySet().stream()
            .map(e -> new SizedUrl(e.getKey(), e.getValue())).toList();
    }

    record SizedUrl(String size, String url) {}

    @SchemaMapping(typeName = "RatingSummary", field = "distribution")
    List<StarCount> distribution(RatingSummary rating) {
        return rating.distribution() == null ? List.of() : rating.distribution().entrySet().stream()
            .sorted(Map.Entry.<Integer, Integer>comparingByKey().reversed())
            .map(e -> new StarCount(e.getKey(), e.getValue())).toList();
    }

    record StarCount(int stars, int count) {}

    /** One attribute and the values it may take; values of one attribute are OR-ed. */
    record AttributeFilter(String code, List<String> values) {}

    // ------------------------------------------------------------------ helpers

    private UUID storeId(StoreContext context) {
        return stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
    }

    private static UUID marketId() {
        return CommerceContextHolder.find().map(CommerceContext::marketId).orElse(null);
    }

    /** Bounded the same way for every client: an agent cannot ask for the whole catalogue at once. */
    private static int pageSize(int requested) {
        return Math.clamp(requested, 1, 48);
    }

    private static Map<String, Set<String>> attributes(List<AttributeFilter> filters) {
        if (filters == null) return Map.of();
        Map<String, Set<String>> byCode = new LinkedHashMap<>();
        for (AttributeFilter filter : filters) {
            if (filter.values() == null || filter.values().isEmpty()) continue;
            byCode.computeIfAbsent(filter.code(), k -> new LinkedHashSet<>()).addAll(filter.values());
        }
        return byCode;
    }

    private static BigDecimal decimal(Double value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }
}
