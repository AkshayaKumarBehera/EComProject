package com.fashion.commerce.catalog.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fashion.commerce.catalog.api.ProductCopy;

import java.util.List;
import java.util.UUID;

/**
 * Localized product text.
 *
 * <p>One place resolves a display name, so the fallback chain — requested
 * locale, then the platform default, then the product code — is identical
 * everywhere. Duplicating it per caller is how a wishlist and a listing end up
 * disagreeing about what a product is called.
 */
@Repository
public class ProductTranslationRepository {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;

    public ProductTranslationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /**
     * Name, summary and description for one product.
     *
     * <p>The fallback is per column rather than per row: a locale that has
     * translated the name but not yet the description should show the
     * translated name and the default description, not fall back wholesale.
     */
    public ProductCopy copyOf(UUID productId, String locale) {
        List<ProductCopy> found = jdbc.query("""
            SELECT COALESCE(t.name, tf.name, p.code)   AS name,
                   COALESCE(t.summary, tf.summary)     AS summary,
                   COALESCE(t.description, tf.description) AS description
              FROM product p
              LEFT JOIN product_translation t  ON t.product_id  = p.id AND t.locale = ?
              LEFT JOIN product_translation tf ON tf.product_id = p.id AND tf.locale = ?
             WHERE p.id = ?
            """,
            (rs, n) -> new ProductCopy(rs.getString("name"), rs.getString("summary"),
                rs.getString("description")),
            locale == null ? DEFAULT_LOCALE : locale, DEFAULT_LOCALE, productId);
        return found.isEmpty() ? null : found.getFirst();
    }

    public String displayName(UUID productId) {
        return displayName(productId, DEFAULT_LOCALE);
    }

    public String displayName(UUID productId, String locale) {
        List<String> found = jdbc.queryForList("""
            SELECT COALESCE(t.name, tf.name, p.code)
              FROM product p
              LEFT JOIN product_translation t  ON t.product_id  = p.id AND t.locale = ?
              LEFT JOIN product_translation tf ON tf.product_id = p.id AND tf.locale = ?
             WHERE p.id = ?
            """, String.class, locale, DEFAULT_LOCALE, productId);
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * Writes one locale's copy. The admin surface only ever edits the default
     * locale today — a locale picker is a real future need, not this one.
     */
    public void upsert(UUID productId, String locale, String name, String summary, String description) {
        jdbc.update("""
            INSERT INTO product_translation (product_id, locale, name, summary, description)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (product_id, locale)
            DO UPDATE SET name = EXCLUDED.name, summary = EXCLUDED.summary,
                          description = EXCLUDED.description
            """, productId, locale, name, summary, description);
    }
}
