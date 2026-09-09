package com.fashion.commerce.catalog.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Localized names for an axis ('size' → 'Size') and its values ('xl' →
 * 'Extra Large') — the same fallback chain as {@link ProductTranslationRepository},
 * covering both tables since an admin screen always needs axis and value
 * names together.
 */
@Repository
public class VariantAxisTranslationRepository {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;

    public VariantAxisTranslationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String axisName(UUID axisId, String locale) {
        List<String> found = jdbc.queryForList("""
            SELECT COALESCE(t.name, tf.name, a.code)
              FROM variant_axis a
              LEFT JOIN variant_axis_translation t  ON t.axis_id = a.id AND t.locale = ?
              LEFT JOIN variant_axis_translation tf ON tf.axis_id = a.id AND tf.locale = ?
             WHERE a.id = ?
            """, String.class, locale, DEFAULT_LOCALE, axisId);
        return found.isEmpty() ? null : found.getFirst();
    }

    public void upsertAxisName(UUID axisId, String locale, String name) {
        jdbc.update("""
            INSERT INTO variant_axis_translation (axis_id, locale, name) VALUES (?, ?, ?)
            ON CONFLICT (axis_id, locale) DO UPDATE SET name = EXCLUDED.name
            """, axisId, locale, name);
    }

    public String valueName(UUID valueId, String locale) {
        List<String> found = jdbc.queryForList("""
            SELECT COALESCE(t.name, tf.name, v.code)
              FROM variant_axis_value v
              LEFT JOIN variant_axis_value_translation t  ON t.value_id = v.id AND t.locale = ?
              LEFT JOIN variant_axis_value_translation tf ON tf.value_id = v.id AND tf.locale = ?
             WHERE v.id = ?
            """, String.class, locale, DEFAULT_LOCALE, valueId);
        return found.isEmpty() ? null : found.getFirst();
    }

    public void upsertValueName(UUID valueId, String locale, String name) {
        jdbc.update("""
            INSERT INTO variant_axis_value_translation (value_id, locale, name) VALUES (?, ?, ?)
            ON CONFLICT (value_id, locale) DO UPDATE SET name = EXCLUDED.name
            """, valueId, locale, name);
    }
}
