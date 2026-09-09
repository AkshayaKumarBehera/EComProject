package com.fashion.commerce.store.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The Website-scoped counterpart to {@link StoreDirectory}: a minimal,
 * read-only lookup for a foreign module (e.g. {@code catalog}'s per-website
 * publishing) that needs to confirm a website id is real without depending on
 * the {@code Website} JPA entity itself.
 */
@Component
public class WebsiteDirectory {

    private final JdbcTemplate jdbc;

    public WebsiteDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public boolean exists(UUID websiteId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM website WHERE id = ?", Integer.class, websiteId);
        return n != null && n > 0;
    }
}
