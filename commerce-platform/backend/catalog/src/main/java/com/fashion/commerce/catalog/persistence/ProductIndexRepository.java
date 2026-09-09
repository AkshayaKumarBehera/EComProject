package com.fashion.commerce.catalog.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/**
 * The indexing projection, in as few queries as possible.
 *
 * <p>Four batched reads per page of products rather than a join that would
 * multiply rows six ways: a product with three colourways, five attributes and
 * two categories produces thirty rows in a single flat join, and reassembling
 * that in Java is both slower and easier to get wrong than four grouped reads.
 */
@Repository
public class ProductIndexRepository {

    private final JdbcTemplate jdbc;

    public ProductIndexRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** The core row: identity, copy, brand, image, price range, rating. */
    public record Core(UUID productId, String code, String name, String summary,
                       String description, String brand, String imageKey,
                       BigDecimal priceFrom, BigDecimal priceTo, BigDecimal highestMrp,
                       BigDecimal rating, int reviewCount, Instant createdAt) {}

    public List<Core> cores(Collection<UUID> productIds, UUID storeId,
                            String currency, String locale, String fallbackLocale) {
        if (productIds.isEmpty()) return List.of();
        return jdbc.query("""
            WITH candidate AS (
              SELECT pv.product_id, pv.id AS variant_id, pr.amount, pr.mrp,
                     (CASE WHEN pr.variant_id IS NOT NULL THEN 100
                           WHEN pr.product_id IS NOT NULL THEN 50 ELSE 10 END)
                   + (CASE WHEN pr.store_id IS NOT NULL THEN 5 ELSE 0 END) AS specificity
                FROM product_variant pv
                JOIN price_row pr ON (pr.variant_id = pv.id OR pr.product_id = pv.product_id)
               WHERE pv.product_id = ANY(?) AND pv.status = 'ACTIVE'
                 AND pr.currency = ? AND pr.min_qty <= 1
                 -- A price only some customers can be charged must never reach a
                 -- public index, let alone order one.
                 AND pr.segment_id IS NULL
                 AND (pr.store_id IS NULL OR pr.store_id = ?)
                 AND (pr.valid_from IS NULL OR pr.valid_from <= now())
                 AND (pr.valid_to   IS NULL OR pr.valid_to   >= now())
            ), best AS (
              SELECT DISTINCT ON (variant_id) product_id, amount, mrp
                FROM candidate ORDER BY variant_id, specificity DESC, amount ASC
            ), priced AS (
              SELECT product_id, MIN(amount) AS price_from, MAX(amount) AS price_to,
                     MAX(mrp) AS highest_mrp
                FROM best GROUP BY product_id
            )
            SELECT p.id, p.code,
                   COALESCE(t.name, tf.name, p.code) AS name,
                   COALESCE(t.summary, tf.summary)   AS summary,
                   COALESCE(t.description, tf.description) AS description,
                   b.name AS brand, m.storage_key AS image_key,
                   priced.price_from, priced.price_to, priced.highest_mrp,
                   p.average_rating, p.review_count, p.created_at
              FROM product p
              JOIN priced ON priced.product_id = p.id
              LEFT JOIN product_translation t  ON t.product_id  = p.id AND t.locale = ?
              LEFT JOIN product_translation tf ON tf.product_id = p.id AND tf.locale = ?
              LEFT JOIN brand b ON b.id = p.brand_id
              LEFT JOIN LATERAL (
                    SELECT md.storage_key FROM media_assignment pm
                      JOIN media_asset md ON md.id = pm.media_id
                     WHERE pm.target_type = 'PRODUCT' AND pm.target_id = p.id
                       AND pm.variant_id IS NULL
                     ORDER BY pm.position LIMIT 1) m ON true
             WHERE p.status = 'ACTIVE'
            """,
            (rs, n) -> new Core(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("summary"), rs.getString("description"),
                rs.getString("brand"), rs.getString("image_key"),
                rs.getBigDecimal("price_from"), rs.getBigDecimal("price_to"),
                rs.getBigDecimal("highest_mrp"), rs.getBigDecimal("average_rating"),
                rs.getInt("review_count"),
                Optional.ofNullable(rs.getTimestamp("created_at")).map(Timestamp::toInstant)
                    .orElse(Instant.EPOCH)),
            productIds.toArray(UUID[]::new), currency, storeId, locale, fallbackLocale);
    }

    /**
     * Category codes and names per product, ancestors included.
     *
     * <p>The recursive walk happens here, once per index build, so that a
     * shopper filtering "Women" is a containment check at query time rather than
     * a recursive CTE per search.
     */
    public Map<UUID, List<String[]>> categories(Collection<UUID> productIds, String locale,
                                                String fallbackLocale) {
        Map<UUID, List<String[]>> byProduct = new LinkedHashMap<>();
        if (productIds.isEmpty()) return byProduct;
        jdbc.query("""
            WITH RECURSIVE pinned AS (
              SELECT pc.product_id, pc.category_id
                FROM product_category pc WHERE pc.product_id = ANY(?)
            ), lineage AS (
              SELECT product_id, category_id FROM pinned
              UNION
              SELECT l.product_id, cp.parent_id
                FROM lineage l JOIN category_parent cp ON cp.category_id = l.category_id
            )
            SELECT DISTINCT l.product_id, c.code,
                   COALESCE(ct.name, ctf.name, c.code) AS name
              FROM lineage l
              JOIN category c ON c.id = l.category_id
              LEFT JOIN category_translation ct  ON ct.category_id  = c.id AND ct.locale = ?
              LEFT JOIN category_translation ctf ON ctf.category_id = c.id AND ctf.locale = ?
            """,
            rs -> {
                byProduct.computeIfAbsent(rs.getObject("product_id", UUID.class),
                    k -> new ArrayList<>()).add(new String[]{rs.getString("code"), rs.getString("name")});
            },
            productIds.toArray(UUID[]::new), locale, fallbackLocale);
        return byProduct;
    }

    /** Facetable attribute values per product, as display labels keyed by code. */
    public Map<UUID, Map<String, List<String>>> attributes(Collection<UUID> productIds,
                                                           String locale, String fallbackLocale) {
        Map<UUID, Map<String, List<String>>> byProduct = new LinkedHashMap<>();
        if (productIds.isEmpty()) return byProduct;
        jdbc.query("""
            SELECT pav.product_id, ad.code AS attribute_code, ao.code AS option_code
              FROM product_attribute_value pav
              JOIN attribute_definition ad ON ad.id = pav.attribute_id
              JOIN attribute_option ao ON ao.id = pav.option_id
             WHERE pav.product_id = ANY(?) AND ad.facetable
             ORDER BY ad.position, ao.position
            """,
            rs -> {
                byProduct.computeIfAbsent(rs.getObject("product_id", UUID.class),
                        k -> new LinkedHashMap<>())
                    .computeIfAbsent(rs.getString("attribute_code"), k -> new ArrayList<>())
                    .add(rs.getString("option_code"));
            },
            // Cast so the array stays ONE parameter: a lone UUID[] passed to an
            // Object... method is spread into separate arguments, and the query
            // then sees N parameters where it declared one.
            (Object) productIds.toArray(UUID[]::new));
        return byProduct;
    }

    /** Colour swatches and sellable variant ids per product. */
    public Map<UUID, List<String>> swatches(Collection<UUID> productIds) {
        Map<UUID, List<String>> byProduct = new LinkedHashMap<>();
        if (productIds.isEmpty()) return byProduct;
        jdbc.query("""
            SELECT DISTINCT pv.product_id, vav.code
              FROM product_variant pv
              JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
              JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
              JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
             WHERE pv.product_id = ANY(?) AND pv.status = 'ACTIVE'
             ORDER BY pv.product_id, vav.code
            """,
            rs -> {
                byProduct.computeIfAbsent(rs.getObject("product_id", UUID.class),
                    k -> new ArrayList<>()).add(rs.getString("code"));
            },
            // Cast so the array stays ONE parameter: a lone UUID[] passed to an
            // Object... method is spread into separate arguments, and the query
            // then sees N parameters where it declared one.
            (Object) productIds.toArray(UUID[]::new));
        return byProduct;
    }

    /** Size values per product — the same shape as {@link #swatches}, over the 'size' axis instead. */
    public Map<UUID, List<String>> sizes(Collection<UUID> productIds) {
        Map<UUID, List<String>> byProduct = new LinkedHashMap<>();
        if (productIds.isEmpty()) return byProduct;
        jdbc.query("""
            SELECT DISTINCT pv.product_id, vav.code
              FROM product_variant pv
              JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
              JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
              JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'size'
             WHERE pv.product_id = ANY(?) AND pv.status = 'ACTIVE'
             ORDER BY pv.product_id, vav.code
            """,
            rs -> {
                byProduct.computeIfAbsent(rs.getObject("product_id", UUID.class),
                    k -> new ArrayList<>()).add(rs.getString("code"));
            },
            (Object) productIds.toArray(UUID[]::new));
        return byProduct;
    }

    /**
     * Collection codes and names per product, store-scoped.
     *
     * <p>Mirrors {@link #categories}: a merchandising grouping ("Festive Edit
     * 26") rather than a taxonomy placement, so a product can carry several at
     * once. {@code collection_store} gates visibility the same way
     * {@code product_store} gates the product itself — a collection launched
     * for one storefront must not leak into another's filter panel.
     */
    public Map<UUID, List<String[]>> collections(Collection<UUID> productIds, UUID storeId,
                                                 String locale, String fallbackLocale) {
        Map<UUID, List<String[]>> byProduct = new LinkedHashMap<>();
        if (productIds.isEmpty()) return byProduct;
        jdbc.query("""
            SELECT pc.product_id, c.code,
                   COALESCE(t.name, tf.name, c.code) AS name
              FROM product_collection pc
              JOIN collection c ON c.id = pc.collection_id AND c.status = 'ACTIVE'
              JOIN collection_store cs ON cs.collection_id = c.id AND cs.store_id = ?
              LEFT JOIN collection_translation t  ON t.collection_id  = c.id AND t.locale = ?
              LEFT JOIN collection_translation tf ON tf.collection_id = c.id AND tf.locale = ?
             WHERE pc.product_id = ANY(?)
            """,
            rs -> {
                byProduct.computeIfAbsent(rs.getObject("product_id", UUID.class),
                    k -> new ArrayList<>()).add(new String[]{rs.getString("code"), rs.getString("name")});
            },
            storeId, locale, fallbackLocale, productIds.toArray(UUID[]::new));
        return byProduct;
    }

    public Map<UUID, List<UUID>> variantIds(Collection<UUID> productIds) {
        Map<UUID, List<UUID>> byProduct = new LinkedHashMap<>();
        if (productIds.isEmpty()) return byProduct;
        jdbc.query("SELECT product_id, id FROM product_variant "
                 + "WHERE product_id = ANY(?) AND status = 'ACTIVE'",
            rs -> {
                byProduct.computeIfAbsent(rs.getObject("product_id", UUID.class),
                    k -> new ArrayList<>()).add(rs.getObject("id", UUID.class));
            },
            // Cast so the array stays ONE parameter: a lone UUID[] passed to an
            // Object... method is spread into separate arguments, and the query
            // then sees N parameters where it declared one.
            (Object) productIds.toArray(UUID[]::new));
        return byProduct;
    }

    public List<UUID> publishedIn(UUID storeId) {
        return jdbc.queryForList("""
            SELECT p.id FROM product p
              JOIN product_store ps ON ps.product_id = p.id AND ps.store_id = ? AND ps.visible
             WHERE p.status = 'ACTIVE'
            """, UUID.class, storeId);
    }

    public List<UUID> storesPublishing(UUID productId) {
        return jdbc.queryForList(
            "SELECT store_id FROM product_store WHERE product_id = ? AND visible",
            UUID.class, productId);
    }

    public List<UUID> allProductIds() {
        return jdbc.queryForList("SELECT id FROM product", UUID.class);
    }
}
