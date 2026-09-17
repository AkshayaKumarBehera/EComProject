package com.fashion.commerce.recommendation.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Future AI/recommendations boundary. Ranking, models and provider selection
 * stay behind this API so the commerce domains never depend on an AI vendor.
 */
public interface RecommendationService {

    List<Recommendation> forCustomer(Optional<UUID> customerId, UUID productId, int limit);

    record Recommendation(UUID productId, String reason, double score) {}
}
