package com.fashion.commerce.catalog.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Localized category text — the same fallback chain as
 * {@link ProductTranslationRepository}, kept separate because a category has
 * no summary field and product code is a poor stand-in for `find and replace`
 * reuse across two genuinely different tables.
 */
@Repository
public class CategoryTranslationRepository {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;

    public CategoryTranslationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String displayName(UUID categoryId) {
        return displayName(categoryId, DEFAULT_LOCALE);
    }

    public String displayName(UUID categoryId, String locale) {
        List<String> found = jdbc.queryForList("""
            SELECT COALESCE(t.name, tf.name, c.code)
              FROM category c
              LEFT JOIN category_translation t  ON t.category_id = c.id AND t.locale = ?
              LEFT JOIN category_translation tf ON tf.category_id = c.id AND tf.locale = ?
             WHERE c.id = ?
            """, String.class, locale, DEFAULT_LOCALE, categoryId);
        return found.isEmpty() ? null : found.getFirst();
    }

    public record CategoryCopy(String name, String description) {}

    /**
     * Name and description together, one query — used by the admin tree so an
     * edit form can pre-fill its description field instead of blanking it out
     * on the first save.
     */
    public CategoryCopy copyOf(UUID categoryId, String locale) {
        List<CategoryCopy> found = jdbc.query("""
            SELECT COALESCE(t.name, tf.name, c.code) AS name,
                   COALESCE(t.description, tf.description) AS description
              FROM category c
              LEFT JOIN category_translation t  ON t.category_id = c.id AND t.locale = ?
              LEFT JOIN category_translation tf ON tf.category_id = c.id AND tf.locale = ?
             WHERE c.id = ?
            """, (rs, n) -> new CategoryCopy(rs.getString("name"), rs.getString("description")),
            locale, DEFAULT_LOCALE, categoryId);
        return found.isEmpty() ? null : found.getFirst();
    }

    public void upsert(UUID categoryId, String locale, String name, String description) {
        jdbc.update("""
            INSERT INTO category_translation (category_id, locale, name, description)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (category_id, locale)
            DO UPDATE SET name = EXCLUDED.name, description = EXCLUDED.description
            """, categoryId, locale, name, description);
    }
}
