package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.ProductCompositionService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultProductCompositionService implements ProductCompositionService {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;

    DefaultProductCompositionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCategoryView> categoriesOf(String productCode) {
        return jdbc.query("""
            SELECT c.id, c.code, c.status, COALESCE(t.name, c.code) AS name,
                   cat.code AS catalog_code, cat.name AS catalog_name
              FROM product p
              JOIN product_category pc ON pc.product_id = p.id
              JOIN category c          ON c.id = pc.category_id
              JOIN catalog cat         ON cat.id = c.catalog_id
              LEFT JOIN LATERAL (
                  SELECT tr.name FROM category_translation tr
                   WHERE tr.category_id = c.id
                   ORDER BY (tr.locale = ?) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             WHERE p.code = ?
             ORDER BY cat.code, COALESCE(t.name, c.code)
            """,
            (rs, n) -> new ProductCategoryView(rs.getObject("id", UUID.class),
                rs.getString("code"), rs.getString("name"), rs.getString("status"),
                rs.getString("catalog_code"), rs.getString("catalog_name")),
            DEFAULT_LOCALE, productCode);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductReferenceView> referencesOf(String productCode) {
        // Every type in one call. The existing service reads one type at a time,
        // which suits a storefront rail asking for "similar items" and not a
        // screen whose job is to show everything this product points at.
        return jdbc.query("""
            SELECT target.id, target.code, target.status,
                   COALESCE(t.name, target.code) AS name,
                   r.reference_type, r.position
              FROM product source
              JOIN product_reference r ON r.source_product_id = source.id
              JOIN product target      ON target.id = r.target_product_id
              LEFT JOIN LATERAL (
                  SELECT tr.name FROM product_translation tr
                   WHERE tr.product_id = target.id
                   ORDER BY (tr.locale = ?) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             WHERE source.code = ? AND r.active
             ORDER BY r.reference_type, r.position, target.code
            """,
            (rs, n) -> new ProductReferenceView(rs.getObject("id", UUID.class),
                rs.getString("code"), rs.getString("name"), rs.getString("status"),
                rs.getString("reference_type"), rs.getInt("position")),
            DEFAULT_LOCALE, productCode);
    }
}
