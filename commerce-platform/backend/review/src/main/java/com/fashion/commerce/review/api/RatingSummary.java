package com.fashion.commerce.review.api;

import java.math.BigDecimal;
import java.util.Map;

/**
 * What a product page shows above the reviews.
 *
 * <p>The distribution is carried, not just the average: four stars from two
 * people and four stars from four hundred are different claims, and a bimodal
 * split — lots of fives and lots of ones — is information an average destroys.
 *
 * <p>{@code fitVerdict} is the apparel-specific part. It is the modal answer
 * rather than a mean, because "runs small" and "runs large" averaging out to
 * "true to size" would be actively misleading.
 */
public record RatingSummary(BigDecimal average, int reviewCount,
                            Map<Integer, Integer> distribution,
                            String fitVerdict, int fitResponses) {

    public static RatingSummary empty() {
        return new RatingSummary(null, 0, Map.of(), null, 0);
    }
}
