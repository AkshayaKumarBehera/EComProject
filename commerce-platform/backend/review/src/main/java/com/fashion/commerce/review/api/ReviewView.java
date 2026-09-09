package com.fashion.commerce.review.api;

import java.time.Instant;
import java.util.UUID;

public record ReviewView(UUID id, String productCode, int rating, String title, String body,
                         String authorName, boolean verifiedPurchase, String fitFeedback,
                         String status, int helpfulCount, Instant createdAt) {}
