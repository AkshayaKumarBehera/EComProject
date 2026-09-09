package com.fashion.commerce.catalog.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;

/**
 * Display labels for attributes and their options.
 *
 * <p>Read as two flat maps rather than through the entity graph, because a spec
 * table wants every label for a product at once and lazy-loading a translation
 * per option is how a seven-row table becomes fifteen queries.
 *
 * <p>The codes are the fallback. A missing translation should show
 * {@code craft_work} — ugly, obvious, and fixable by a merchandiser — rather
 * than blank a row that a customer is relying on.
 */
@Repository
public class AttributeLabelRepository
        implements com.fashion.commerce.catalog.api.AttributeLabels {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;

    public AttributeLabelRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Attribute code → display name. */
    @Override
    public Map<String, String> attributeLabels(String locale) {
        Map<String, String> labels = new HashMap<>();
        jdbc.query("""
            SELECT d.code, COALESCE(t.name, tf.name, d.code) AS label
              FROM attribute_definition d
              LEFT JOIN attribute_definition_translation t  ON t.attribute_id = d.id AND t.locale = ?
              LEFT JOIN attribute_definition_translation tf ON tf.attribute_id = d.id AND tf.locale = ?
            """,
            rs -> { labels.put(rs.getString("code"), rs.getString("label")); },
            locale == null ? DEFAULT_LOCALE : locale, DEFAULT_LOCALE);
        return labels;
    }

    /** Option code → display label, keyed as {@code attributeCode/optionCode}. */
    @Override
    public Map<String, String> optionLabels(String locale) {
        Map<String, String> labels = new HashMap<>();
        jdbc.query("""
            SELECT d.code AS attribute_code, o.code AS option_code,
                   COALESCE(t.label, tf.label, o.code) AS label
              FROM attribute_option o
              JOIN attribute_definition d ON d.id = o.attribute_id
              LEFT JOIN attribute_option_translation t  ON t.option_id = o.id AND t.locale = ?
              LEFT JOIN attribute_option_translation tf ON tf.option_id = o.id AND tf.locale = ?
            """,
            rs -> { labels.put(rs.getString("attribute_code") + "/" + rs.getString("option_code"),
                               rs.getString("label")); },
            locale == null ? DEFAULT_LOCALE : locale, DEFAULT_LOCALE);
        return labels;
    }
}
