package com.fashion.commerce.storefront.web;

import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.security.CurrentCustomer;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;

/**
 * Everything a product page shows, composed from catalog, pricing, inventory,
 * media, reviews and navigation in one place.
 *
 * <p>Shared by the REST endpoint and the GraphQL {@code product} query, so the
 * two cannot drift: a price, a stock figure or a withdrawn product is answered
 * the same way whichever API asked.
 */
@Component
public class StorefrontProductDetails {

    private final ProductQueryService products;
    private final AttributeService attributes;
    private final MediaService media;
    private final ProductReferenceService references;
    private final ProductListingService listings;
    private final com.fashion.commerce.review.api.ReviewService reviews;
    private final CatalogNavigationService navigation;
    private final PriceRangeService priceRanges;
    private final InventoryService inventory;
    private final StoreDirectory stores;
    private final PricingService pricing;
    private final PricingContextFactory pricingContexts;

    public StorefrontProductDetails(ProductQueryService products,
                                    AttributeService attributes,
                                    MediaService media,
                                    ProductReferenceService references,
                                    ProductListingService listings,
                                    com.fashion.commerce.review.api.ReviewService reviews,
                                    CatalogNavigationService navigation,
                                    PriceRangeService priceRanges,
                                    InventoryService inventory,
                                    StoreDirectory stores, PricingService pricing,
                                    PricingContextFactory pricingContexts) {
        this.products = products;
        this.attributes = attributes;
        this.media = media;
        this.references = references;
        this.listings = listings;
        this.reviews = reviews;
        this.navigation = navigation;
        this.priceRanges = priceRanges;
        this.inventory = inventory;
        this.stores = stores;
        this.pricing = pricing;
        this.pricingContexts = pricingContexts;
    }

    public ProductDetailView detail(String code, UUID variantId, String imageFormat) {

        StoreContext ctx = StoreContextHolder.require();
        UUID storeId = stores.idForCode(ctx.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", ctx.storeCode()));

        // The market comes from the resolved context, not from the store: the
        // same SKU in the same store sells at a different figure in India and
        // the UK, and that is a merchandising decision rather than an FX rate.
        // Null on the legacy X-Store path, where a store-wide price applies.
        UUID marketId = CommerceContextHolder.find()
            .map(com.fashion.commerce.shared.context.CommerceContext::marketId).orElse(null);
        // Assortment and pricing key on the reusable Market; warehouses are
        // configured per Market-on-this-Website, so availability needs that id.
        UUID websiteMarketId = CommerceContextHolder.find()
            .map(com.fashion.commerce.shared.context.CommerceContext::websiteMarketId).orElse(null);

        // Market-narrowed, so a product withdrawn here 404s exactly as an
        // unpublished one does. Resolving it and merely hiding the buy button
        // would leave it reachable by anyone who reads the response.
        ProductSummary product = products.findByCodeInMarket(code, storeId, marketId)
            .orElseThrow(() -> BusinessException.notFound("Product", code));

        List<UUID> variants = products.sellableVariantIds(code);

        // Availability is resolved per variant against the whole store, so the
        // picker can disable a sold-out size rather than letting a customer pick
        // it and fail at checkout.
        List<ProductDetailView.SellableVariant> options = products.variantsOf(code).stream()
            .filter(VariantOption::isSellable)
            .map(option -> {
                // Market-scoped: a market that sources from a subset of the
                // store's warehouses must not advertise stock it cannot ship.
                int available = inventory.availableInMarket(option.id(), storeId, websiteMarketId);
                return new ProductDetailView.SellableVariant(option.id(), option.sku(),
                    option.axes(), available, available > 0);
            })
            .toList();

        if (variantId != null && options.stream().noneMatch(option -> option.id().equals(variantId))) {
            throw BusinessException.unprocessable("product.variant_not_in_product",
                "The selected variant does not belong to this product");
        }

        PriceQuery template = new PriceQuery(
            null, product.id(), null, Set.of(), storeId, marketId,
            ctx.currency().getCurrencyCode(), 1, Instant.now());

        return new ProductDetailView(
            product,
            products.copyFor(code, ctx.locale().toLanguageTag()).orElse(null),
            navigation.breadcrumbForProduct(code, storeId, ctx.locale().toLanguageTag()),
            priceRanges.rangeFor(template, variants).orElse(null),
            reviews.summaryFor(code),
            options,
            attributes.valuesFor(code, ctx.locale().toLanguageTag()),
            media.galleryFor(code, variantId, imageFormat),
            recommendations(code, storeId, marketId, ctx),
            selectedPrice(variantId, product.id()));
    }


    /**
     * The reference types that become rails, in the order they are shown.
     *
     * <p>Every type the schema allows. A merchandiser who links two products is
     * saying something about them, and the only reason the PDP used to show one
     * of these was that only one was ever asked for — a curated SIMILAR link had
     * no effect anywhere, which is indistinguishable from the feature not
     * existing.
     */
    private static final List<String> RAIL_TYPES =
        List.of("COMPLETE_THE_LOOK", "SIMILAR", "ACCESSORY", "CROSS_SELL", "UP_SELL");

    /**
     * Curated recommendations, resolved to full listing items.
     *
     * <p>One listing query per populated type rather than one per product: a
     * rail of eight would otherwise be eight round trips. Types with no
     * references are skipped entirely, so the storefront renders only what a
     * merchandiser actually curated.
     */
    private List<ProductDetailView.RecommendationRail> recommendations(
            String code, UUID storeId, UUID marketId, StoreContext ctx) {

        List<ProductDetailView.RecommendationRail> rails = new ArrayList<>();
        for (String type : RAIL_TYPES) {
            List<String> codes = references.referencesOf(code, type).stream()
                .map(ProductSummary::code)
                .toList();
            if (codes.isEmpty()) continue;

            // Through the listing query, so store visibility and market
            // assortment apply. A reference to something this storefront cannot
            // sell is dropped rather than shown as a dead tile.
            List<ProductListItem> items = listings.byCodes(codes, storeId, marketId,
                ctx.currency().getCurrencyCode(), ctx.locale().toLanguageTag()).items();
            if (!items.isEmpty()) {
                rails.add(new ProductDetailView.RecommendationRail(type, items));
            }
        }
        return List.copyOf(rails);
    }

    private ProductDetailView.SelectedSkuPrice selectedPrice(UUID variantId, UUID productId) {
        if (variantId == null) return null;
        // Organization, segments and the active contract all come from the
        // authenticated customer through one factory shared with the cart, so
        // the price shown here is resolved by the same rules that will charge it.
        PricingContext context = pricingContexts.forCustomer(CommerceContextHolder.require(),
            CurrentCustomer.find().orElse(null), Instant.now());

        return pricing.resolvePrice(context, PriceRequest.sku(variantId, productId, BigDecimal.ONE))
            .map(price -> {
                BigDecimal savings = price.listPrice().amount().subtract(price.sellingPrice().amount())
                    .max(BigDecimal.ZERO);
                BigDecimal percentage = price.listPrice().amount().signum() == 0
                    ? BigDecimal.ZERO
                    : savings.multiply(BigDecimal.valueOf(100))
                        .divide(price.listPrice().amount(), 2, RoundingMode.HALF_UP);
                return new ProductDetailView.SelectedSkuPrice(variantId,
                    price.listPrice().amount(), price.sellingPrice().amount(),
                    price.sellingPrice().currency().getCurrencyCode(), savings, percentage);
            }).orElse(null);
    }

}
