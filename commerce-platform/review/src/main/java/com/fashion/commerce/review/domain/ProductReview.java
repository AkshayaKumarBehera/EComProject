package com.fashion.commerce.review.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One customer's opinion of a product.
 *
 * <p>Starts PENDING. A review is published text carrying the brand's name next
 * to it, and the cost of a moderation queue is far lower than the cost of the
 * one review that should never have gone live.
 */
@Entity
@Table(name = "product_review")
public class ProductReview extends BaseEntity {

    @Column(name = "product_id", nullable = false) private UUID productId;
    @Column(name = "variant_id")                   private UUID variantId;
    @Column(name = "store_id")                     private UUID storeId;
    @Column(name = "customer_id")                  private UUID customerId;
    @Column(name = "order_id")                     private UUID orderId;

    @Column(name = "author_name", length = 120) private String authorName;
    @Column(name = "rating", nullable = false)  private short rating;
    @Column(name = "title", length = 200)       private String title;
    @Column(name = "body")                      private String body;
    @Column(name = "locale", length = 20)       private String locale;

    @Column(name = "verified_purchase", nullable = false) private boolean verifiedPurchase;
    @Column(name = "fit_feedback", length = 20)           private String fitFeedback;

    @Column(name = "status", nullable = false, length = 20) private String status = "PENDING";
    @Column(name = "moderated_by", length = 120)            private String moderatedBy;
    @Column(name = "moderated_at")                          private Instant moderatedAt;
    @Column(name = "moderation_note", length = 500)         private String moderationNote;

    @Column(name = "helpful_count", nullable = false)  private int helpfulCount;
    @Column(name = "reported_count", nullable = false) private int reportedCount;

    protected ProductReview() {}

    public ProductReview(UUID productId, UUID variantId, UUID storeId, UUID customerId,
                         UUID orderId, String authorName, int rating, String title,
                         String body, String locale, String fitFeedback) {
        this.productId = productId;
        this.variantId = variantId;
        this.storeId = storeId;
        this.customerId = customerId;
        this.orderId = orderId;
        this.authorName = authorName;
        this.rating = (short) rating;
        this.title = title;
        this.body = body;
        this.locale = locale;
        this.fitFeedback = fitFeedback;
        // Written from a delivered order, which is the only way this storefront
        // accepts a review at all.
        this.verifiedPurchase = orderId != null;
    }

    public void approve(String moderator) { moderate("APPROVED", moderator, null); }

    public void reject(String moderator, String note) { moderate("REJECTED", moderator, note); }

    /**
     * Moves the review to a moderation outcome.
     *
     * <p>Taking a published review down is allowed, and so is reinstating one
     * after an appeal — those are the whole point of moderation, and an earlier
     * version of this guard refused both by treating any moderated review as
     * final. What is refused is re-applying the outcome the review already has:
     * that decides nothing and would overwrite the record of who decided it and
     * when.
     */
    private void moderate(String next, String moderator, String note) {
        if (next.equals(status)) {
            throw BusinessException.unprocessable("review.already_moderated",
                "This review is already " + status.toLowerCase());
        }
        this.status = next;
        this.moderatedBy = moderator;
        this.moderationNote = note;
        this.moderatedAt = Instant.now();
    }

    public void countVote(boolean helpful) {
        if (helpful) helpfulCount++;
        else if (helpfulCount > 0) helpfulCount--;
    }

    public UUID getProductId() { return productId; }
    public UUID getCustomerId() { return customerId; }
    public String getAuthorName() { return authorName; }
    public int getRating() { return rating; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getStatus() { return status; }
    public String getFitFeedback() { return fitFeedback; }
    public boolean isVerifiedPurchase() { return verifiedPurchase; }
    public int getHelpfulCount() { return helpfulCount; }
    public boolean isPublished() { return "APPROVED".equals(status); }
}
