package com.fashion.commerce.storefront.web;

import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/storefront/v1/product-details")
class ProductDetailController {

    private final ProductQueryService products;
    private final AttributeService attributes;
    private final MediaService media;
    private final ProductReferenceService references;
    private final com.fashion.commerce.review.api.ReviewService reviews;
    private final CatalogNavigationService navigation;
    private final PriceRangeService priceRanges;
    private final InventoryService inventory;
    private final StoreDirectory stores;

    ProductDetailController(ProductQueryService products,
                            AttributeService attributes,
                            MediaService media,
                            ProductReferenceService references,
                            com.fashion.commerce.review.api.ReviewService reviews,
                            CatalogNavigationService navigation,
                            PriceRangeService priceRanges,
                            InventoryService inventory,
                            StoreDirectory stores) {
        this.products = products;
        this.attributes = attributes;
        this.media = media;
        this.references = references;
        this.reviews = reviews;
        this.navigation = navigation;
        this.priceRanges = priceRanges;
        this.inventory = inventory;
        this.stores = stores;
    }

    @GetMapping("/{code}")
    ProductDetailView get(@PathVariable String code,
                          @RequestParam(required = false) UUID variantId,
                          @RequestParam(defaultValue = "zoom") String imageFormat) {

        StoreContext ctx = StoreContextHolder.require();
        UUID storeId = stores.idForCode(ctx.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", ctx.storeCode()));

        ProductSummary product = products.findByCodeInStore(code, storeId)
            .orElseThrow(() -> BusinessException.notFound("Product", code));

        List<UUID> variants = products.sellableVariantIds(code);

        // Availability is resolved per variant against the whole store, so the
        // picker can disable a sold-out size rather than letting a customer pick
        // it and fail at checkout.
        List<ProductDetailView.SellableVariant> options = products.variantsOf(code).stream()
            .filter(VariantOption::isSellable)
            .map(option -> {
                int available = inventory.availableInStore(option.id(), storeId);
                return new ProductDetailView.SellableVariant(option.id(), option.sku(),
                    option.axes(), available, available > 0);
            })
            .toList();

        PriceQuery template = new PriceQuery(
            null, product.id(), null, Set.of(), storeId,
            ctx.currency().getCurrencyCode(), 1, Instant.now());

        return new ProductDetailView(
            product,
            products.copyFor(code, ctx.locale().toLanguageTag()).orElse(null),
            navigation.breadcrumbForProduct(code, ctx.locale().toLanguageTag()),
            priceRanges.rangeFor(template, variants).orElse(null),
            reviews.summaryFor(code),
            options,
            attributes.valuesFor(code, ctx.locale().toLanguageTag()),
            media.galleryFor(code, variantId, imageFormat),
            references.referencesOf(code, "COMPLETE_THE_LOOK"));
    }
}
