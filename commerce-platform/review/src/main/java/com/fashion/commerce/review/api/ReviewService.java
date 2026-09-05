package com.fashion.commerce.review.api;

import java.util.List;
import java.util.UUID;

public interface ReviewService {

    /**
     * Writes a review.
     *
     * <p>Only a customer who bought the product and had it delivered may write
     * one. That is a stricter rule than most marketplaces apply, and it is the
     * right one for a single-brand storefront: it removes the entire category of
     * review spam rather than employing someone to moderate it.
     */
    ReviewView write(ReviewCommand command, UUID customerId);

    /**
     * Writes a review with no account behind it.
     *
     * <p>Exists because the OCC contract specifies an anonymous review endpoint,
     * and the storefront's own rule — only a customer who took delivery may
     * review — would make that endpoint refuse every request it ever received.
     *
     * <p>The two are reconciled by {@code verifiedPurchase}, which is finally
     * doing the job the column was created for: storefront reviews are tied to a
     * delivered order and say so, these are not. Both land in the same moderation
     * queue, so what an anonymous writer can do is create work for a moderator,
     * not put words on the site.
     *
     * @param alias the display name the writer chose; never an email or a phone
     */
    ReviewView writeAnonymous(ReviewCommand command, String alias);

    /** Approved reviews for a product, newest first. */
    List<ReviewView> publishedFor(String productCode);

    RatingSummary summaryFor(String productCode);

    List<ReviewView> writtenBy(UUID customerId);

    /** Marks a review helpful. One vote per customer, enforced by the table. */
    void markHelpful(UUID reviewId, UUID customerId, boolean helpful);

    // ------------------------------------------------------------ moderation

    List<ReviewView> awaitingModeration();

    ReviewView approve(UUID reviewId, String moderator);

    ReviewView reject(UUID reviewId, String moderator, String note);
}
