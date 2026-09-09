package com.fashion.commerce.review.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.review.api.*;
import com.fashion.commerce.review.persistence.ProductReviewRepository;
import com.fashion.commerce.review.persistence.ReviewAggregateRepository;
import com.fashion.commerce.review.persistence.ReviewVoteRepository;
import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
class DefaultReviewService implements ReviewService {

    private static final Set<String> FIT_VERDICTS =
        Set.of("RUNS_SMALL", "TRUE_TO_SIZE", "RUNS_LARGE");

    private final ProductReviewRepository reviews;
    private final ReviewVoteRepository votes;
    private final ReviewAggregateRepository aggregates;
    private final ProductQueryService products;
    private final OrderQueryService orders;
    private final OutboxWriter outbox;

    DefaultReviewService(ProductReviewRepository reviews, ReviewVoteRepository votes,
                         ReviewAggregateRepository aggregates, ProductQueryService products,
                         OrderQueryService orders, OutboxWriter outbox) {
        this.reviews = reviews;
        this.votes = votes;
        this.aggregates = aggregates;
        this.products = products;
        this.orders = orders;
        this.outbox = outbox;
    }

    // ---------------------------------------------------------------- writing

    @Override
    @Transactional
    public ReviewView write(ReviewCommand command, UUID customerId) {
        ProductSummary product = products.findByCode(command.productCode())
            .orElseThrow(() -> BusinessException.notFound("Product", command.productCode()));

        validate(command);

        // Delivered, not merely ordered. An opinion of a garment nobody has held
        // is not a review, and an order still in transit is exactly what a
        // fraudulent reviewer would use.
        UUID orderId = orders.deliveredPurchaseOf(customerId, product.id())
            .orElseThrow(() -> BusinessException.unprocessable("review.not_purchased",
                "You can review this once your order has been delivered"));

        reviews.findByProductIdAndCustomerId(product.id(), customerId).ifPresent(existing -> {
            // One voice per customer. Five reviews from one unhappy afternoon
            // move the average as though five people disliked it.
            throw BusinessException.conflict("review.already_written",
                "You have already reviewed this product");
        });

        ProductReview review = reviews.save(new ProductReview(
            product.id(), command.variantId(), null, customerId, orderId,
            null, command.rating(), command.title(), command.body(), null,
            command.fitFeedback()));

        outbox.publish("REVIEW", review.getId(), "ReviewSubmitted", Map.of(
            "reviewId", review.getId().toString(),
            "productCode", command.productCode(),
            "rating", String.valueOf(command.rating())));

        return view(review, command.productCode());
    }

    @Override
    @Transactional
    public ReviewView writeAnonymous(ReviewCommand command, String alias) {
        ProductSummary product = products.findByCode(command.productCode())
            .orElseThrow(() -> BusinessException.notFound("Product", command.productCode()));
        validate(command);

        // No customer, so no order and no verified purchase — and deliberately no
        // duplicate check either: without an account there is nothing to
        // deduplicate against, and keying off an IP or an alias would be trivial
        // to defeat while blocking two people in the same household.
        ProductReview review = reviews.save(new ProductReview(
            product.id(), command.variantId(), null, null, null,
            displayName(alias), command.rating(), command.title(), command.body(), null,
            command.fitFeedback()));

        outbox.publish("REVIEW", review.getId(), "ReviewSubmitted", Map.of(
            "reviewId", review.getId().toString(),
            "productCode", command.productCode(),
            "rating", String.valueOf(command.rating()),
            "anonymous", "true"));

        return view(review, command.productCode());
    }

    /** Falls back rather than exposing anything; an alias is free text from a stranger. */
    private String displayName(String alias) {
        return alias == null || alias.isBlank() ? "Anonymous" : alias.trim();
    }

    @Override
    @Transactional
    public void markHelpful(UUID reviewId, UUID customerId, boolean helpful) {
        ProductReview review = require(reviewId);
        if (!review.isPublished()) {
            throw BusinessException.notFound("Review", reviewId);
        }
        if (customerId.equals(review.getCustomerId())) {
            throw BusinessException.unprocessable("review.own_vote",
                "You cannot vote on your own review");
        }
        // One vote per customer, which the table's primary key already
        // guarantees; checking first turns a constraint violation into an
        // answer the customer can understand.
        if (votes.exists(reviewId, customerId)) {
            throw BusinessException.conflict("review.already_voted",
                "You have already voted on this review");
        }

        votes.record(reviewId, customerId, helpful ? "HELPFUL" : "NOT_HELPFUL");
        review.countVote(helpful);
    }

    // ------------------------------------------------------------- moderation

    @Override
    @Transactional(readOnly = true)
    public List<ReviewView> awaitingModeration() {
        return reviews.findByStatusOrderByCreatedAtAsc("PENDING").stream()
            .map(r -> view(r, codeOf(r))).toList();
    }

    @Override
    @Transactional
    public ReviewView approve(UUID reviewId, String moderator) {
        ProductReview review = require(reviewId);
        review.approve(moderator);
        // The aggregate only counts approved reviews, so it moves here rather
        // than when the review was written.
        recalculate(review.getProductId());
        publishModeration(review, "ReviewApproved");
        return view(review, codeOf(review));
    }

    @Override
    @Transactional
    public ReviewView reject(UUID reviewId, String moderator, String note) {
        ProductReview review = require(reviewId);
        review.reject(moderator, note);
        // Recalculated on rejection too: a review that was approved and later
        // taken down must stop counting, and an incremental counter is exactly
        // what silently keeps it.
        recalculate(review.getProductId());
        publishModeration(review, "ReviewRejected");
        return view(review, codeOf(review));
    }

    // ---------------------------------------------------------------- reading

    @Override
    @Transactional(readOnly = true)
    public List<ReviewView> publishedFor(String productCode) {
        UUID productId = requireProduct(productCode).id();
        return reviews.findByProductIdAndStatusOrderByCreatedAtDesc(productId, "APPROVED").stream()
            .map(r -> view(r, productCode)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RatingSummary summaryFor(String productCode) {
        UUID productId = requireProduct(productCode).id();

        Map<Integer, Integer> distribution = new TreeMap<>();
        int total = 0;
        long weighted = 0;
        for (Object[] row : reviews.ratingDistribution(productId)) {
            int stars = ((Number) row[0]).intValue();
            int count = ((Number) row[1]).intValue();
            distribution.put(stars, count);
            total += count;
            weighted += (long) stars * count;
        }
        if (total == 0) return RatingSummary.empty();

        BigDecimal average = BigDecimal.valueOf(weighted)
            .divide(BigDecimal.valueOf(total), 1, java.math.RoundingMode.HALF_UP);

        // The modal verdict, not a mean. "Runs small" and "runs large" averaging
        // out to "true to size" would be worse than saying nothing.
        String verdict = null;
        int best = 0, responses = 0;
        for (Object[] row : reviews.fitDistribution(productId)) {
            int count = ((Number) row[1]).intValue();
            responses += count;
            if (count > best) { best = count; verdict = (String) row[0]; }
        }

        return new RatingSummary(average, total, distribution, verdict, responses);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewView> writtenBy(UUID customerId) {
        return reviews.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
            .map(r -> view(r, codeOf(r))).toList();
    }

    // ----------------------------------------------------------------- detail

    /**
     * Recomputes the product's rating from its approved reviews.
     *
     * <p>The flush is not optional. The status change lives in the persistence
     * context until commit, and the aggregate is plain SQL — without flushing,
     * it reads the row as it was before moderation and writes an average that
     * ignores the very review just approved.
     */
    private void recalculate(UUID productId) {
        reviews.flush();
        aggregates.recalculate(productId);
    }

    private void validate(ReviewCommand command) {
        if (command.rating() < 1 || command.rating() > 5) {
            throw BusinessException.unprocessable("review.invalid_rating",
                "A rating must be between 1 and 5 stars");
        }
        if (command.fitFeedback() != null && !FIT_VERDICTS.contains(command.fitFeedback())) {
            throw BusinessException.unprocessable("review.invalid_fit",
                "Fit feedback must be one of " + FIT_VERDICTS);
        }
    }

    private ProductReview require(UUID reviewId) {
        return reviews.findById(reviewId)
            .orElseThrow(() -> BusinessException.notFound("Review", reviewId));
    }

    private ProductSummary requireProduct(String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }

    private String codeOf(ProductReview review) {
        return products.findById(review.getProductId()).map(ProductSummary::code).orElse(null);
    }

    private void publishModeration(ProductReview review, String eventType) {
        outbox.publish("REVIEW", review.getId(), eventType, Map.of(
            "reviewId", review.getId().toString(),
            "productId", review.getProductId().toString(),
            "status", review.getStatus()));
    }

    private ReviewView view(ProductReview review, String productCode) {
        return new ReviewView(review.getId(), productCode, review.getRating(),
            review.getTitle(), review.getBody(),
            // Falls back to a first name rather than exposing an email or a
            // phone number, which is what the customer record actually holds.
            review.getAuthorName() == null ? "Verified buyer" : review.getAuthorName(),
            review.isVerifiedPurchase(), review.getFitFeedback(), review.getStatus(),
            review.getHelpfulCount(), review.getCreatedAt());
    }
}
