package com.fashion.commerce.storefront.web;

import com.fashion.commerce.catalog.api.CategoryNode;
import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.api.ProductAttribute;
import com.fashion.commerce.catalog.api.ProductCopy;
import com.fashion.commerce.catalog.api.ProductListItem;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.pricing.api.PriceRange;
import com.fashion.commerce.review.api.RatingSummary;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.math.BigDecimal;

/**
 * One PDP payload, assembled from several bounded contexts.
 *
 * <p>Composition happens here, at the edge, rather than by giving catalog a
 * dependency on pricing or inventory. That is what keeps the modules
 * independently deployable later — the seam that would have to be cut is
 * already cut.
 */
public record ProductDetailView(ProductSummary product,
                                ProductCopy copy,
                                List<CategoryNode> breadcrumb,
                                PriceRange price,
                                RatingSummary rating,
                                List<SellableVariant> variants,
                                List<ProductAttribute> attributes,
                                List<MediaView> gallery,
                                List<RecommendationRail> recommendations,
                                SelectedSkuPrice selectedPrice) {

    /**
     * One rail of merchandiser-curated recommendations.
     *
     * <p>Full listing items rather than bare summaries: a recommendation with no
     * picture and no price is a link, and the PDP rendered these as a list of
     * names for exactly that reason — there was nothing else to draw.
     *
     * <p>Resolved through the same listing query the grids use, so a referenced
     * product that is not published in this store, or withdrawn in this market,
     * does not appear. A curated link must not become a route to something the
     * shopper cannot buy.
     *
     * <p>{@code type} is the raw reference type. The label belongs to the
     * storefront, which is where copy is translated.
     */
    public record RecommendationRail(String type, List<ProductListItem> products) {}

    /** Storefront-safe authoritative price for the explicitly selected SKU. */
    public record SelectedSkuPrice(UUID variantId, BigDecimal listPrice,
                                   BigDecimal sellingPrice, String currency,
                                   BigDecimal savingsAmount,
                                   BigDecimal savingsPercentage) {}

    /**
     * One size or colourway the customer can pick.
     *
     * <p>{@code available} is a count, not a boolean, so the page can say "only
     * 2 left" — which is true and useful — without the API having to decide what
     * counts as low. {@code inStock} exists because that is the question the
     * button asks, and deriving it in three places invites three answers.
     */
    public record SellableVariant(UUID id, String sku, Map<String, String> axes,
                                  int available, boolean inStock) {}
}
