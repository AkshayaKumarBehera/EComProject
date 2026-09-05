package com.fashion.commerce.review.api;

import java.util.UUID;

/**
 * What a customer writes.
 *
 * <p>{@code fitFeedback} is separate from the star rating on purpose. On an
 * apparel page "runs small" is more actionable than four stars — it tells the
 * next shopper which size to order, which is the single most common reason a
 * garment comes back.
 */
public record ReviewCommand(String productCode, UUID variantId, int rating,
                            String title, String body, String fitFeedback) {}
