package com.fashion.commerce.store.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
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

    /**
     * This website's own theme, if it has been given one.
     *
     * <p>Empty means inherit the store's, which is what most websites do. The
     * caller falls back rather than this method resolving it, because the store
     * profile the caller already holds carries that value — fetching it again
     * here would be a second query for something it has in hand.
     */
    public Optional<String> themeCode(UUID websiteId) {
        if (websiteId == null) return Optional.empty();
        List<String> found = jdbc.query(
            "SELECT theme_code FROM website WHERE id = ?",
            (rs, n) -> rs.getString(1), websiteId);
        return found.isEmpty() || found.get(0) == null || found.get(0).isBlank()
            ? Optional.empty() : Optional.of(found.get(0));
    }
}
