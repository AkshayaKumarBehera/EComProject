package com.fashion.commerce.storefront.web;

import com.fashion.commerce.catalog.api.CategoryNode;
import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.api.ProductAttribute;
import com.fashion.commerce.catalog.api.ProductCopy;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.pricing.api.PriceRange;
import com.fashion.commerce.review.api.RatingSummary;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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
                                List<ProductSummary> completeTheLook) {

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
