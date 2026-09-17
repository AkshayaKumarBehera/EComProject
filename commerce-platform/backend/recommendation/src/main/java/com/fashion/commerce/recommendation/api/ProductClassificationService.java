package com.fashion.commerce.recommendation.api;

import java.util.List;
import java.util.UUID;

/**
 * Human-in-the-loop classification boundary for catalogue onboarding.
 *
 * <p>An implementation may call a vision/language model using product images
 * and merchant copy, but it may only create a {@link ClassificationSuggestion}.
 * Publishing attributes remains the catalogue module's responsibility and must
 * happen after a merchandiser explicitly approves individual suggestions.
 */
public interface ProductClassificationService {

    ClassificationSuggestion suggest(ClassificationRequest request);

    ClassificationSuggestion approve(UUID suggestionId, List<ApprovedValue> values,
                                     String approvedBy);

    ClassificationSuggestion reject(UUID suggestionId, String rejectedBy, String reason);

    record ClassificationRequest(String productCode, List<String> imageUrls, String description) {}

    record SuggestedCategory(String categoryCode, double confidence, String evidence) {}

    /** Attribute codes and option codes are catalog-owned vocabulary values. */
    record SuggestedValue(String attributeCode, String optionCode, double confidence,
                          String evidence) {}

    /** The reviewer may accept, amend, or omit any individual model proposal. */
    record ApprovedValue(String attributeCode, String optionCode) {}

    record ClassificationSuggestion(UUID id, String productCode, Status status,
                                    SuggestedCategory category,
                                    List<SuggestedValue> suggestions,
                                    String reviewedBy, String reviewReason) {
        public enum Status { PENDING_REVIEW, APPROVED, REJECTED }
    }
}
