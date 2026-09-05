package com.fashion.commerce.review.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Helpful votes.
 *
 * <p>A plain table with a composite primary key and no entity of its own: the
 * row is nothing but the fact that a customer voted, and giving it a JPA
 * identity would add a lifecycle to something that only ever appears once.
 */
@Repository
public class ReviewVoteRepository {

    private final JdbcTemplate jdbc;

    public ReviewVoteRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public boolean exists(UUID reviewId, UUID customerId) {
        Integer n = jdbc.queryForObject(
            "SELECT count(*) FROM review_vote WHERE review_id = ? AND customer_id = ?",
            Integer.class, reviewId, customerId);
        return n != null && n > 0;
    }

    public void record(UUID reviewId, UUID customerId, String vote) {
        jdbc.update("INSERT INTO review_vote (review_id, customer_id, vote) VALUES (?, ?, ?)",
            reviewId, customerId, vote);
    }
}
