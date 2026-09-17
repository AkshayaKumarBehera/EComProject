package com.fashion.commerce.catalog.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fashion.commerce.catalog.api.ProductFilter;

import java.math.BigDecimal;
import java.util.*;

/**
 * Read-side queries for navigation and listings.
 *
 * <p>JDBC rather than JPA because these are projections across five tables that
 * exist only to fill a screen. Mapping them through entities would load
 * aggregates nobody mutates and reintroduce the N+1 the listing endpoint exists
 * to remove.
 */
@Repository
public class CatalogListingRepository {

    private final JdbcTemplate jdbc;

    public CatalogListingRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record CategoryRow(UUID id, String code, String name, UUID parentId, int position) {}
    public record ListingRow(UUID id, String code, String name, String brandName,
                             String imageKey, BigDecimal rating, int reviewCount,
                             BigDecimal priceFrom, BigDecimal priceTo,
                             BigDecimal highestMrp) {}
    public record PriceRow(UUID productId, BigDecimal from, BigDecimal to, BigDecimal highestMrp) {}

    /**
     * Every category with its parent edge, for building a navigation tree in one
     * round trip. Names fall back to the store default locale, then to the code —
     * a missing translation must degrade to something renderable rather than a
     * blank menu item.
     */
    /**
     * The whole taxonomy as parent/child edges, in display order.
     *
     * <p>The position comes from the edge where there is one, and from the
     * category itself where there is not. Only roots fall into the second case:
     * a department has no parent edge, so before it had its own position every
     * root sorted at 0 and the tie broke on the name — which is how the menu
     * ended up alphabetical.
     */
    public List<CategoryRow> categoryEdges(String locale, String fallbackLocale) {
        return jdbc.query("""
            SELECT c.id, c.code,
                   COALESCE(t.name, tf.name, c.code) AS name,
                   cp.parent_id, COALESCE(cp.position, c.position, 0) AS position
              FROM category c
              LEFT JOIN category_translation t  ON t.category_id  = c.id AND t.locale = ?
              LEFT JOIN category_translation tf ON tf.category_id = c.id AND tf.locale = ?
              LEFT JOIN category_parent cp      ON cp.category_id = c.id
             WHERE c.status = 'ACTIVE'
             ORDER BY position, name
            """,
            (rs, n) -> new CategoryRow(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getObject("parent_id", UUID.class), rs.getInt("position")),
            locale, fallbackLocale);
    }

    /** Products directly or indirectly in any of the given categories, visible in the store. */
    /**
     * The sellable set for a listing: products visible in the store, in scope,
     * and carrying a price a member of the public can actually be charged.
     *
     * <p>Shared by the count and the page so the two cannot disagree. They used
     * to: the count included every visible product while the page dropped the
     * unpriced ones afterwards, so "1&ndash;24 of 312" overstated the results and
     * the final page could come back short.
     *
     * <p>The price resolution mirrors {@code PriceRow.specificity()} — a
     * variant-level row beats a style-level row for that variant, and only then
     * does the minimum across variants mean anything. Segment-targeted rows are
     * excluded outright: a price only some customers can be charged must never
     * order or populate a public listing.
     *
     * <p>Parameter order is fixed by the text: store, categories, currency, store.
     */
    /** A query fragment with the parameters it expects, kept together so they cannot drift. */
    private record Sql(String text, List<Object> params) {}

    /**
     * Excludes products withdrawn in the shopper's market.
     *
     * <p>No null guard is needed and none is written: with a null market id the
     * inner query matches no rows, so {@code NOT EXISTS} is true for everything
     * and the predicate filters nothing. That is exactly the store-wide
     * behaviour every caller had before markets existed.
     *
     * <p>One fragment, applied everywhere a listing decides what a shopper can
     * see, so the grid, its count and its facets cannot disagree about a
     * withdrawal — the same reason the sellable CTE is shared at all.
     */
    private static final String NOT_WITHDRAWN_IN_MARKET = """
                 AND NOT EXISTS (SELECT 1 FROM product_market pm
                                  WHERE pm.product_id = p.id AND pm.market_id = ?
                                    AND NOT pm.available)
        """;

    /**
     * The sellable set for a listing: products visible in the store, in scope,
     * carrying a price a member of the public can be charged, and matching the
     * customer's filters.
     *
     * <p>Shared by the count, the page and the facet counts so none of the three
     * can disagree. They used to: the count included every visible product while
     * the page dropped the unpriced ones afterwards, so "1&ndash;24 of 312"
     * overstated the results and the last page came back short.
     *
     * <p>The price resolution mirrors {@code PriceRow.specificity()} — a
     * variant-level row beats a style-level row for that variant, and only then
     * does the minimum across variants mean anything. Segment-targeted rows are
     * excluded outright: a price only some customers can be charged must never
     * order, filter or populate a public listing.
     */
    private Sql sellable(Collection<UUID> categoryIds, UUID storeId, UUID marketId, String currency,
                         ProductFilter filter) {
        List<Object> params = new ArrayList<>();
        StringBuilder attributeClauses = new StringBuilder();

        params.add(storeId);
        params.add(categoryIds.toArray(UUID[]::new));
        params.add(marketId);

        // One EXISTS per selected facet: OR within it, AND across facets. A
        // single join with an IN list would instead match a product that is
        // cotton OR festive, which is not what ticking two boxes means.
        // size/color/category/collection are Tier-1 axes and structural
        // groupings rather than EAV attributes, so each reads its own table
        // family instead of product_attribute_value.
        filter.attributes().forEach((attributeCode, values) -> {
            if (values.isEmpty()) return;
            // Plural facet codes deliberately: "size" is already the page-size
            // parameter and "category" the single hard-scoping category code,
            // so the checkbox filters use "sizes"/"categories" instead.
            switch (attributeCode) {
                case "sizes", "colors" -> {
                    String axis = attributeCode.equals("sizes") ? "size" : "color";
                    attributeClauses.append("""
                             AND EXISTS (SELECT 1 FROM product_variant pv
                                           JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
                                           JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
                                           JOIN variant_axis va ON va.id = vav.axis_id AND va.code = '%s'
                                          WHERE pv.product_id = p.id AND pv.status = 'ACTIVE'
                                            AND vav.code = ANY(?))
                        """.formatted(axis));
                    params.add(values.toArray(String[]::new));
                }
                case "categories" -> {
                    attributeClauses.append("""
                             AND EXISTS (SELECT 1 FROM product_category pc2
                                           JOIN category c2 ON c2.id = pc2.category_id
                                          WHERE pc2.product_id = p.id AND c2.code = ANY(?))
                        """);
                    params.add(values.toArray(String[]::new));
                }
                case "collections" -> {
                    attributeClauses.append("""
                             AND EXISTS (SELECT 1 FROM product_collection pcol
                                           JOIN collection col ON col.id = pcol.collection_id
                                          WHERE pcol.product_id = p.id AND col.code = ANY(?))
                        """);
                    params.add(values.toArray(String[]::new));
                }
                default -> {
                    attributeClauses.append("""
                             AND EXISTS (SELECT 1 FROM product_attribute_value pav
                                           JOIN attribute_definition ad ON ad.id = pav.attribute_id
                                           JOIN attribute_option ao ON ao.id = pav.option_id
                                          WHERE pav.product_id = p.id AND ad.code = ?
                                            AND ao.code = ANY(?))
                        """);
                    params.add(attributeCode);
                    params.add(values.toArray(String[]::new));
                }
            }
        });

        params.add(currency);
        params.add(storeId);
        params.add(marketId);   // pr.market_id filter

        String priceClause = "";
        if (filter.priceMin() != null) { priceClause += " AND MIN(amount) >= ?"; }
        if (filter.priceMax() != null) { priceClause += " AND MIN(amount) <= ?"; }
        if (filter.minDiscountPercent() != null) {
            // Guarded against a missing or non-positive MRP: a product with no
            // "was" price has no discount to compute, and must never read as
            // 100% off just because the denominator is null.
            priceClause += " AND MAX(mrp) IS NOT NULL AND MAX(mrp) > 0"
                         + " AND (MAX(mrp) - MIN(amount)) * 100 / MAX(mrp) >= ?";
        }
        if (filter.priceMin() != null) params.add(filter.priceMin());
        if (filter.priceMax() != null) params.add(filter.priceMax());
        if (filter.minDiscountPercent() != null) params.add(filter.minDiscountPercent());

        String text = """
            WITH scope AS (
              SELECT p.id, p.code, p.created_at, p.brand_id,
                 p.average_rating, p.review_count
                FROM product p
                JOIN product_store ps ON ps.product_id = p.id AND ps.store_id = ? AND ps.visible
               WHERE p.status = 'ACTIVE'
                 AND EXISTS (SELECT 1 FROM product_category pc
                              WHERE pc.product_id = p.id AND pc.category_id = ANY(?))
"""
            + NOT_WITHDRAWN_IN_MARKET + """
            %s
            ), candidate AS (
              SELECT pv.product_id, pv.id AS variant_id, pr.amount, pr.mrp,
                     (CASE WHEN pr.variant_id IS NOT NULL THEN 100
                           WHEN pr.product_id IS NOT NULL THEN 50 ELSE 10 END)
                   + (CASE WHEN pr.store_id IS NOT NULL THEN 5 ELSE 0 END)
                   -- Market outranks store, mirroring PriceRow.specificity()'s +8.
                   -- Without it a listing would show the store-wide figure while
                   -- the product page shows the market one.
                   + (CASE WHEN pr.market_id IS NOT NULL THEN 8 ELSE 0 END) AS specificity
                FROM product_variant pv
                JOIN price_row pr ON (pr.variant_id = pv.id OR pr.product_id = pv.product_id)
               WHERE pv.product_id IN (SELECT id FROM scope)
                 AND pv.status = 'ACTIVE'
                 AND pr.currency = ?
                 AND pr.min_qty <= 1
                 AND pr.segment_id IS NULL
                 AND (pr.store_id IS NULL OR pr.store_id = ?)
                 -- Without this another market's price is a candidate here, and
                 -- India's figure could set a UK listing's "from" price.
                 AND (pr.market_id IS NULL OR pr.market_id = ?)
                 AND (pr.valid_from IS NULL OR pr.valid_from <= now())
                 AND (pr.valid_to   IS NULL OR pr.valid_to   >= now())
            ), best AS (
              SELECT DISTINCT ON (variant_id) product_id, amount, mrp
                FROM candidate ORDER BY variant_id, specificity DESC, amount ASC
            ), priced AS (
              SELECT product_id, MIN(amount) AS price_from, MAX(amount) AS price_to,
                     MAX(mrp) AS highest_mrp
                FROM best GROUP BY product_id
               HAVING true%s
            )
            """.formatted(attributeClauses, priceClause);

        return new Sql(text, params);
    }

    public long countInCategories(Collection<UUID> categoryIds, UUID storeId, UUID marketId,
                                  String currency, ProductFilter filter) {
        if (categoryIds.isEmpty()) return 0;
        Sql cte = sellable(categoryIds, storeId, marketId, currency, filter);
        Long total = jdbc.queryForObject(cte.text() + """
            SELECT count(*) FROM scope s JOIN priced ON priced.product_id = s.id
            """, Long.class, cte.params().toArray());
        return total == null ? 0 : total;
    }

    /**
     * One page of listing tiles, priced.
     *
     * <p>The price is resolved inside this query rather than fetched for the page
     * afterwards, because {@code ORDER BY} and {@code LIMIT} have to see the same
     * number. Sorting the fetched page in Java ordered 24 rows that had already
     * been chosen by date, so "price low to high" produced a page 2 cheaper than
     * page 1.
     */
    public List<ListingRow> listInCategories(Collection<UUID> categoryIds, UUID storeId, UUID marketId,
                                             String currency, ProductFilter filter,
                                             String locale, String fallbackLocale,
                                             String orderBy, int limit, int offset) {
        if (categoryIds.isEmpty()) return List.of();
        Sql cte = sellable(categoryIds, storeId, marketId, currency, filter);
        List<Object> params = new ArrayList<>(cte.params());
        params.add(locale); params.add(fallbackLocale); params.add(limit); params.add(offset);

        return jdbc.query(cte.text() + """
            SELECT s.id, s.code,
                   COALESCE(t.name, tf.name, s.code) AS name,
                   b.name AS brand_name,
                   pm_media.storage_key AS image_key,
                   s.average_rating AS rating, s.review_count,
                   priced.price_from, priced.price_to, priced.highest_mrp
              FROM scope s
              JOIN priced ON priced.product_id = s.id
              LEFT JOIN product_translation t  ON t.product_id  = s.id AND t.locale = ?
              LEFT JOIN product_translation tf ON tf.product_id = s.id AND tf.locale = ?
              LEFT JOIN brand b ON b.id = s.brand_id
              LEFT JOIN LATERAL (
                    SELECT m.storage_key
                      FROM media_assignment pmed
                      JOIN media_asset m ON m.id = pmed.media_id
                     WHERE pmed.target_type = 'PRODUCT' AND pmed.target_id = s.id
                       AND pmed.variant_id IS NULL
                     ORDER BY pmed.position LIMIT 1
              ) pm_media ON true
             ORDER BY %s
             LIMIT ? OFFSET ?
            """.formatted(orderBy),
            (rs, n) -> new ListingRow(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("brand_name"), rs.getString("image_key"),
                rs.getBigDecimal("rating"), rs.getInt("review_count"),
                rs.getBigDecimal("price_from"), rs.getBigDecimal("price_to"),
                rs.getBigDecimal("highest_mrp")),
            params.toArray());
    }

    /**
     * One facet row: how many products in the current result carry this
     * option, and — only for a facet backed by a translation table, like
     * category or collection — its display label. Null for everything else;
     * those resolve their label separately, against {@code AttributeLabels}.
     */
    public record FacetCount(String attributeCode, String optionCode, long count, String optionLabel) {
        public FacetCount(String attributeCode, String optionCode, long count) {
            this(attributeCode, optionCode, count, null);
        }
    }

    /**
     * Counts for one attribute's options, over the result set the other filters
     * describe.
     *
     * <p>Deliberately one call per attribute rather than a single grouped query:
     * each attribute's counts must exclude that attribute's own selection, so
     * they genuinely have different WHERE clauses. Grouping them into one query
     * would be faster and wrong — every facet would collapse to the value already
     * chosen.
     *
     * <p>size/color/category/collection branch to their own table family —
     * see the equivalent branch in {@link #sellable}.
     */
    public List<FacetCount> facetCounts(Collection<UUID> categoryIds, UUID storeId, UUID marketId,
                                        String currency, ProductFilter filter,
                                        String attributeCode, String locale, String fallbackLocale) {
        if (categoryIds.isEmpty()) return List.of();
        Sql cte = sellable(categoryIds, storeId, marketId, currency, filter.without(attributeCode));

        return switch (attributeCode) {
            case "sizes", "colors" -> {
                String axis = attributeCode.equals("sizes") ? "size" : "color";
                List<Object> params = new ArrayList<>(cte.params());
                yield jdbc.query(cte.text() + """
                    SELECT vav.code AS option_code, count(DISTINCT s.id) AS n
                      FROM scope s
                      JOIN priced ON priced.product_id = s.id
                      JOIN product_variant pv ON pv.product_id = s.id AND pv.status = 'ACTIVE'
                      JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
                      JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
                      JOIN variant_axis va ON va.id = vav.axis_id AND va.code = '%s'
                     GROUP BY vav.code
                     ORDER BY n DESC, vav.code
                    """.formatted(axis),
                    (rs, n) -> new FacetCount(attributeCode, rs.getString("option_code"), rs.getLong("n")),
                    params.toArray());
            }
            case "categories" -> {
                List<Object> params = new ArrayList<>(cte.params());
                params.add(locale); params.add(fallbackLocale);
                yield jdbc.query(cte.text() + """
                    SELECT c.code AS option_code,
                           COALESCE(ct.name, ctf.name, c.code) AS option_label,
                           count(DISTINCT s.id) AS n
                      FROM scope s
                      JOIN priced ON priced.product_id = s.id
                      JOIN product_category pc ON pc.product_id = s.id
                      JOIN category c ON c.id = pc.category_id
                      LEFT JOIN category_translation ct  ON ct.category_id  = c.id AND ct.locale = ?
                      LEFT JOIN category_translation ctf ON ctf.category_id = c.id AND ctf.locale = ?
                     GROUP BY c.code, ct.name, ctf.name
                     ORDER BY n DESC, c.code
                    """,
                    (rs, n) -> new FacetCount(attributeCode, rs.getString("option_code"),
                        rs.getLong("n"), rs.getString("option_label")),
                    params.toArray());
            }
            case "collections" -> {
                List<Object> params = new ArrayList<>(cte.params());
                params.add(storeId); params.add(locale); params.add(fallbackLocale);
                yield jdbc.query(cte.text() + """
                    SELECT col.code AS option_code,
                           COALESCE(ct.name, ctf.name, col.code) AS option_label,
                           count(DISTINCT s.id) AS n
                      FROM scope s
                      JOIN priced ON priced.product_id = s.id
                      JOIN product_collection pcol ON pcol.product_id = s.id
                      JOIN collection col ON col.id = pcol.collection_id AND col.status = 'ACTIVE'
                      JOIN collection_store cs ON cs.collection_id = col.id AND cs.store_id = ?
                      LEFT JOIN collection_translation ct  ON ct.collection_id  = col.id AND ct.locale = ?
                      LEFT JOIN collection_translation ctf ON ctf.collection_id = col.id AND ctf.locale = ?
                     GROUP BY col.code, ct.name, ctf.name
                     ORDER BY n DESC, col.code
                    """,
                    (rs, n) -> new FacetCount(attributeCode, rs.getString("option_code"),
                        rs.getLong("n"), rs.getString("option_label")),
                    params.toArray());
            }
            default -> {
                List<Object> params = new ArrayList<>(cte.params());
                params.add(attributeCode);
                yield jdbc.query(cte.text() + """
                    SELECT ad.code AS attribute_code, ao.code AS option_code,
                           count(DISTINCT s.id) AS n
                      FROM scope s
                      JOIN priced ON priced.product_id = s.id
                      JOIN product_attribute_value pav ON pav.product_id = s.id
                      JOIN attribute_definition ad ON ad.id = pav.attribute_id
                      JOIN attribute_option ao ON ao.id = pav.option_id
                     WHERE ad.code = ?
                     GROUP BY ad.code, ao.code, ao.position
                     ORDER BY ao.position, ao.code
                    """,
                    (rs, n) -> new FacetCount(rs.getString("attribute_code"),
                        rs.getString("option_code"), rs.getLong("n")),
                    params.toArray());
            }
        };
    }

    /** The facetable attributes present on any product in this category, real and virtual alike. */
    public List<String> facetableAttributesIn(Collection<UUID> categoryIds, UUID storeId) {
        if (categoryIds.isEmpty()) return List.of();
        // EXISTS rather than DISTINCT over a join: the attribute row is already
        // unique, so ORDER BY position needs no aggregate and the select list
        // stays the single column the caller reads.
        List<String> codes = new ArrayList<>(jdbc.queryForList("""
            SELECT ad.code
              FROM attribute_definition ad
             WHERE ad.facetable
               AND EXISTS (
                     SELECT 1 FROM product_attribute_value pav
                       JOIN product p ON p.id = pav.product_id
                       JOIN product_store ps ON ps.product_id = p.id
                                            AND ps.store_id = ? AND ps.visible
                      WHERE pav.attribute_id = ad.id AND p.status = 'ACTIVE'
                        AND EXISTS (SELECT 1 FROM product_category pc
                                     WHERE pc.product_id = p.id
                                       AND pc.category_id = ANY(?)))
             ORDER BY ad.position, ad.code
            """, String.class, storeId, categoryIds.toArray(UUID[]::new)));

        UUID[] scope = categoryIds.toArray(UUID[]::new);
        if (existsInScope(scope, storeId, "size")) codes.add("sizes");
        if (existsInScope(scope, storeId, "color")) codes.add("colors");
        if (existsCategoryFacet(scope, storeId)) codes.add("categories");
        if (existsCollectionFacet(scope, storeId)) codes.add("collections");
        return codes;
    }

    private boolean existsInScope(UUID[] categoryIds, UUID storeId, String axisCode) {
        Boolean exists = jdbc.queryForObject("""
            SELECT EXISTS (
              SELECT 1 FROM product_variant pv
                JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
                JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
                JOIN variant_axis va ON va.id = vav.axis_id AND va.code = ?
                JOIN product p ON p.id = pv.product_id
                JOIN product_store ps ON ps.product_id = p.id AND ps.store_id = ? AND ps.visible
               WHERE pv.status = 'ACTIVE' AND p.status = 'ACTIVE'
                 AND EXISTS (SELECT 1 FROM product_category pc
                              WHERE pc.product_id = p.id AND pc.category_id = ANY(?)))
            """, Boolean.class, axisCode, storeId, categoryIds);
        return Boolean.TRUE.equals(exists);
    }

    private boolean existsCategoryFacet(UUID[] categoryIds, UUID storeId) {
        Boolean exists = jdbc.queryForObject("""
            SELECT EXISTS (
              SELECT 1 FROM product_category pc
                JOIN product p ON p.id = pc.product_id
                JOIN product_store ps ON ps.product_id = p.id AND ps.store_id = ? AND ps.visible
               WHERE p.status = 'ACTIVE'
                 AND EXISTS (SELECT 1 FROM product_category pc2
                              WHERE pc2.product_id = p.id AND pc2.category_id = ANY(?)))
            """, Boolean.class, storeId, categoryIds);
        return Boolean.TRUE.equals(exists);
    }

    private boolean existsCollectionFacet(UUID[] categoryIds, UUID storeId) {
        Boolean exists = jdbc.queryForObject("""
            SELECT EXISTS (
              SELECT 1 FROM product_collection pcol
                JOIN collection col ON col.id = pcol.collection_id AND col.status = 'ACTIVE'
                JOIN collection_store cs ON cs.collection_id = col.id AND cs.store_id = ?
                JOIN product p ON p.id = pcol.product_id
                JOIN product_store ps ON ps.product_id = p.id AND ps.store_id = ? AND ps.visible
               WHERE p.status = 'ACTIVE'
                 AND EXISTS (SELECT 1 FROM product_category pc
                              WHERE pc.product_id = p.id AND pc.category_id = ANY(?)))
            """, Boolean.class, storeId, storeId, categoryIds);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * The public price range per product, in one query.
     *
     * <p>Mirrors {@code PriceRow.specificity()} rather than taking a naive
     * MIN(amount): a variant-level row must beat a style-level row for that
     * variant, and only then does the minimum across variants mean anything.
     * Segment-targeted rows are excluded outright — a price only some customers
     * can be charged must never appear on a public listing.
     */
    public List<PriceRow> priceRanges(Collection<UUID> productIds, UUID storeId, UUID marketId,
                                      String currency) {
        if (productIds.isEmpty()) return List.of();
        return jdbc.query("""
            WITH candidate AS (
              SELECT pv.product_id, pv.id AS variant_id, pr.amount, pr.mrp,
                     (CASE WHEN pr.variant_id IS NOT NULL THEN 100
                           WHEN pr.product_id IS NOT NULL THEN 50 ELSE 10 END)
                   + (CASE WHEN pr.store_id IS NOT NULL THEN 5 ELSE 0 END)
                   + (CASE WHEN pr.market_id IS NOT NULL THEN 8 ELSE 0 END) AS specificity
                FROM product_variant pv
                JOIN price_row pr
                  ON (pr.variant_id = pv.id OR pr.product_id = pv.product_id)
               WHERE pv.product_id = ANY(?)
                 AND pv.status = 'ACTIVE'
                 AND pr.currency = ?
                 AND pr.min_qty <= 1
                 AND pr.segment_id IS NULL
                 AND (pr.store_id IS NULL OR pr.store_id = ?)
                 AND (pr.market_id IS NULL OR pr.market_id = ?)
                 AND (pr.valid_from IS NULL OR pr.valid_from <= now())
                 AND (pr.valid_to   IS NULL OR pr.valid_to   >= now())
            ), best AS (
              SELECT DISTINCT ON (variant_id) product_id, amount, mrp
                FROM candidate
               ORDER BY variant_id, specificity DESC, amount ASC
            )
            SELECT product_id, MIN(amount) AS price_from, MAX(amount) AS price_to,
                   MAX(mrp) AS highest_mrp
              FROM best GROUP BY product_id
            """,
            (rs, n) -> new PriceRow(rs.getObject("product_id", UUID.class),
                rs.getBigDecimal("price_from"), rs.getBigDecimal("price_to"),
                rs.getBigDecimal("highest_mrp")),
            productIds.toArray(UUID[]::new), currency, storeId, marketId);
    }

    /**
     * A product's SKUs with every axis value, in one query.
     *
     * <p>Returned as rows of (variant, axis, value) and folded into a map per
     * variant, so a product with two axes costs the same round trip as one with
     * none.
     */
    public List<com.fashion.commerce.catalog.api.VariantOption> variantOptions(UUID productId) {
        Map<UUID, Map<String, String>> axesByVariant = new LinkedHashMap<>();
        Map<UUID, Object[]> meta = new LinkedHashMap<>();

        jdbc.query("""
            SELECT pv.id, pv.sku, pv.position, pv.status, va.code AS axis, vav.code AS value
              FROM product_variant pv
              LEFT JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
              LEFT JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
              LEFT JOIN variant_axis va ON va.id = vav.axis_id
             WHERE pv.product_id = ?
             ORDER BY pv.position, pv.sku, va.position
            """,
            rs -> {
                UUID id = rs.getObject("id", UUID.class);
                meta.putIfAbsent(id, new Object[]{ rs.getString("sku"), rs.getInt("position"),
                                                   rs.getString("status") });
                String axis = rs.getString("axis");
                if (axis != null) {
                    axesByVariant.computeIfAbsent(id, k -> new LinkedHashMap<>())
                        .put(axis, rs.getString("value"));
                }
            },
            productId);

        return meta.entrySet().stream()
            .map(e -> new com.fashion.commerce.catalog.api.VariantOption(
                e.getKey(), (String) e.getValue()[0],
                axesByVariant.getOrDefault(e.getKey(), Map.of()),
                (Integer) e.getValue()[1], (String) e.getValue()[2]))
            .toList();
    }

    /** Colour swatches per product, for the tile's colourway dots. */
    public Map<UUID, List<String>> swatches(Collection<UUID> productIds) {
        if (productIds.isEmpty()) return Map.of();
        Map<UUID, List<String>> result = new LinkedHashMap<>();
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
                result.computeIfAbsent(rs.getObject("product_id", UUID.class),
                    k -> new ArrayList<>()).add(rs.getString("code"));
            },
            (Object) productIds.toArray(UUID[]::new));
        return result;
    }
}
