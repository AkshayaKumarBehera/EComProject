package com.fashion.commerce.review.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Keeps {@code product.average_rating} and {@code product.review_count} in step
 * with the reviews.
 *
 * <p>Denormalised because every listing tile reads them, and a correlated
 * aggregate over {@code product_review} per tile would be the slowest thing on
 * the page. Recomputed from scratch on each change rather than incremented:
 * reviews are written rarely and moderated even more rarely, so the cheap
 * arithmetic is not worth the drift that an incremental counter accumulates
 * after one missed rejection.
 */
@Repository
public class ReviewAggregateRepository {

    private final JdbcTemplate jdbc;

    public ReviewAggregateRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void recalculate(UUID productId) {
        jdbc.update("""
            UPDATE product p
               SET average_rating = agg.average,
                   review_count   = agg.total,
                   updated_at     = now()
              FROM (SELECT round(avg(rating)::numeric, 1) AS average,
                           count(*)                        AS total
                      FROM product_review
                     WHERE product_id = ? AND status = 'APPROVED') AS agg
             WHERE p.id = ?
            """, productId, productId);
    }
}
