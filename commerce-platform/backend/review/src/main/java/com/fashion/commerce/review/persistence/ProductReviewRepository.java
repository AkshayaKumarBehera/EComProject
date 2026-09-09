package com.fashion.commerce.review.persistence;

import com.fashion.commerce.review.domain.ProductReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface ProductReviewRepository extends JpaRepository<ProductReview, UUID> {

    List<ProductReview> findByProductIdAndStatusOrderByCreatedAtDesc(UUID productId, String status);

    List<ProductReview> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);

    List<ProductReview> findByStatusOrderByCreatedAtAsc(String status);

    /** Blocks a second review of the same product, matching the unique index. */
    Optional<ProductReview> findByProductIdAndCustomerId(UUID productId, UUID customerId);

    /**
     * The star distribution for a product, from approved reviews only.
     *
     * <p>Counted in SQL rather than by loading every review: a popular kurta
     * accumulates hundreds, and the product page needs five numbers, not the
     * text of all of them.
     */
    @Query(value = """
        SELECT rating, count(*) AS n
          FROM product_review
         WHERE product_id = CAST(:productId AS uuid) AND status = 'APPROVED'
         GROUP BY rating
        """, nativeQuery = true)
    List<Object[]> ratingDistribution(@Param("productId") UUID productId);

    /** How many approved reviewers gave each fit verdict. */
    @Query(value = """
        SELECT fit_feedback, count(*) AS n
          FROM product_review
         WHERE product_id = CAST(:productId AS uuid) AND status = 'APPROVED'
           AND fit_feedback IS NOT NULL
         GROUP BY fit_feedback
        """, nativeQuery = true)
    List<Object[]> fitDistribution(@Param("productId") UUID productId);
}
