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
    /**
     * The category graph as this store offers it.
     *
     * <p>Categories are one shared taxonomy — deliberately, because two brands
     * describing "Audio" differently is worse than sharing the word. Which part
     * of it a storefront shows is not shared, and a menu built from the whole
     * table put "Electronics" in an apparel header.
     *
     * <h2>Hidden means stocked elsewhere, not empty</h2>
     *
     * A category is dropped only when it demonstrably belongs to another store:
     * something in it or beneath it is for sale, and none of that is for sale
     * here. "Electronics" fails that test in an apparel store and disappears.
     *
     * <p>A category with no products anywhere is kept. Departments like
     * "New in", "Kids" and "Sale" are scaffolding a merchandiser builds before
     * stocking it, and an earlier version of this query — which required stock
     * to appear at all — deleted them from every menu. Emptiness is a
     * merchandising gap, not evidence that a department belongs to somebody
     * else.
     *
     * <p>Both tests are computed as upward closures, because a department never
     * has products pinned directly to it: {@code here} is the ancestors of
     * everything this store sells, {@code anywhere} the ancestors of everything
     * sold at all. Keep when in {@code here}, or absent from {@code anywhere}.
     *
     * <h2>And an override on top</h2>
     *
     * Derivation cannot tell two empty departments apart — "New in" and "Sale"
     * look identical to any rule reading the catalogue — so
     * {@code category_store} settles individual cases either way. A row wins
     * over everything above it; absence keeps deriving.
     *
     * <p>Price is deliberately not part of it. The listing requires one, but
     * navigation is fetched once for the site and is not currency-scoped;
     * making the menu depend on currency would rebuild it on every market
     * switch to hide a department whose products are merely unpriced.
     */
    public List<CategoryRow> categoryEdges(UUID storeId, String locale, String fallbackLocale) {
        return jdbc.query("""
            WITH RECURSIVE here_seed AS (
                SELECT DISTINCT pc.category_id AS id
                  FROM product_category pc
                  JOIN product p  ON p.id = pc.product_id AND p.status = 'ACTIVE'
                  JOIN product_store ps ON ps.product_id = p.id
                                       AND ps.store_id = ? AND ps.visible
            ), here(id) AS (
                SELECT id FROM here_seed
                UNION
                SELECT cp.parent_id FROM here h JOIN category_parent cp ON cp.category_id = h.id
            ), anywhere_seed AS (
                SELECT DISTINCT pc.category_id AS id
                  FROM product_category pc
                  JOIN product p ON p.id = pc.product_id AND p.status = 'ACTIVE'
                  JOIN product_store ps ON ps.product_id = p.id AND ps.visible
            ), anywhere(id) AS (
                SELECT id FROM anywhere_seed
                UNION
                SELECT cp.parent_id FROM anywhere a JOIN category_parent cp ON cp.category_id = a.id
            )
            SELECT c.id, c.code,
                   COALESCE(t.name, tf.name, c.code) AS name,
                   cp.parent_id, COALESCE(cp.position, c.position, 0) AS position
              FROM category c
              LEFT JOIN category_translation t  ON t.category_id  = c.id AND t.locale = ?
              LEFT JOIN category_translation tf ON tf.category_id = c.id AND tf.locale = ?
              LEFT JOIN category_parent cp      ON cp.category_id = c.id
             WHERE c.status = 'ACTIVE'
               AND COALESCE(
                     (SELECT cs.visible FROM category_store cs
                       WHERE cs.category_id = c.id AND cs.store_id = ?),
                     c.id IN (SELECT id FROM here)
                       OR c.id NOT IN (SELECT id FROM anywhere))
             ORDER BY position, name
            """,
            (rs, n) -> new CategoryRow(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getObject("parent_id", UUID.class), rs.getInt("position")),
            storeId, locale, fallbackLocale, storeId);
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
        return sellable(
            "AND EXISTS (SELECT 1 FROM product_category pc\n"
          + "              WHERE pc.product_id = p.id AND pc.category_id = ANY(?))",
            categoryIds.toArray(UUID[]::new), storeId, marketId, currency, filter);
    }

    /**
     * The same sellable definition, narrowed by product code instead of category.
     *
     * <p>Shares one CTE with the category listing deliberately. "Sellable" means
     * visible in this store, active, not withdrawn in this market and publicly
     * priced in this currency — four conditions that a second copy would
     * eventually disagree about, and the disagreement would show as a product
     * priced one way on a listing and another in a rail beside it.
     */
    private Sql sellableByCodes(Collection<String> codes, UUID storeId, UUID marketId,
                                String currency) {
        return sellable("AND p.code = ANY(?)", codes.toArray(String[]::new),
            storeId, marketId, currency,
            new ProductFilter(Map.of(), null, null, null));
    }

    private Sql sellable(String scopePredicate, Object scopeParam, UUID storeId, UUID marketId,
                         String currency, ProductFilter filter) {
        List<Object> params = new ArrayList<>();
        StringBuilder attributeClauses = new StringBuilder();

        params.add(storeId);
        params.add(scopeParam);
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

        // Spliced by concatenation, not by a placeholder: `.formatted` binds to
        // the text block it is written on, not to the whole concatenation, so a
        // %s in the first block here would never be substituted and every
        // argument after it would land one slot early. That produced valid-
        // looking SQL with a literal %s in it and the category filter in the
        // attribute filter's place.
        String text = """
            WITH scope AS (
              SELECT p.id, p.code, p.created_at, p.brand_id,
                 p.average_rating, p.review_count
                FROM product p
                JOIN product_store ps ON ps.product_id = p.id AND ps.store_id = ? AND ps.visible
               WHERE p.status = 'ACTIVE'
                 """ + scopePredicate + """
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

    /**
     * Listing tiles for an explicit set of product codes, priced for this market.
     *
     * <p>Exists so a rail built from codes a browser remembered — "recently
     * viewed" — resolves its prices now rather than replaying whatever it saw
     * when the product was looked at. A tile viewed in the USA and shown in
     * India must not still read $33.99.
     *
     * <p>Order follows the codes given, because the caller's order is recency
     * and the database has no opinion about it. Codes that are not sellable here
     * simply do not come back: the same definition that hides a withdrawn
     * product from a listing hides it from a rail.
     */
    public List<ListingRow> listByCodes(Collection<String> codes, UUID storeId, UUID marketId,
                                        String currency, String locale, String fallbackLocale) {
        if (codes.isEmpty()) return List.of();
        Sql cte = sellableByCodes(codes, storeId, marketId, currency);
        List<Object> params = new ArrayList<>(cte.params());
        params.add(locale); params.add(fallbackLocale); params.add(codes.toArray(String[]::new));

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
             ORDER BY array_position(?, s.code)
            """,
            (rs, n) -> new ListingRow(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("brand_name"), rs.getString("image_key"),
                rs.getBigDecimal("rating"), rs.getInt("review_count"),
                rs.getBigDecimal("price_from"), rs.getBigDecimal("price_to"),
                rs.getBigDecimal("highest_mrp")),
            params.toArray());
    }

    /** One category as a merchandiser sees it: where it stands, and why. */
    public record NavigationRow(UUID id, String code, String name, boolean visible,
                                Boolean decision) {}

    /**
     * Every category with its standing in one store's menu.
     *
     * <p>Distinct from {@link #categoryEdges}, which returns the menu itself.
     * A screen for choosing departments has to show the ones that are
     * <em>not</em> in the menu — they are the whole point — and has to say
     * whether each is that way because somebody decided it or because the
     * catalogue implies it. A list of decisions alone cannot answer the second
     * question, and the derived menu alone cannot answer the first.
     *
     * <p>{@code decision} is null where nobody has chosen; {@code visible} is
     * what the storefront actually renders, decision applied.
     */
    public List<NavigationRow> navigationStanding(UUID storeId, String locale,
                                                  String fallbackLocale) {
        return jdbc.query("""
            WITH RECURSIVE here_seed AS (
                SELECT DISTINCT pc.category_id AS id
                  FROM product_category pc
                  JOIN product p  ON p.id = pc.product_id AND p.status = 'ACTIVE'
                  JOIN product_store ps ON ps.product_id = p.id
                                       AND ps.store_id = ? AND ps.visible
            ), here(id) AS (
                SELECT id FROM here_seed
                UNION
                SELECT cp.parent_id FROM here h JOIN category_parent cp ON cp.category_id = h.id
            ), anywhere_seed AS (
                SELECT DISTINCT pc.category_id AS id
                  FROM product_category pc
                  JOIN product p ON p.id = pc.product_id AND p.status = 'ACTIVE'
                  JOIN product_store ps ON ps.product_id = p.id AND ps.visible
            ), anywhere(id) AS (
                SELECT id FROM anywhere_seed
                UNION
                SELECT cp.parent_id FROM anywhere a JOIN category_parent cp ON cp.category_id = a.id
            )
            SELECT DISTINCT c.id, c.code,
                   COALESCE(t.name, tf.name, c.code) AS name,
                   cs.visible AS decision,
                   COALESCE(cs.visible,
                            c.id IN (SELECT id FROM here)
                              OR c.id NOT IN (SELECT id FROM anywhere)) AS visible
              FROM category c
              LEFT JOIN category_translation t  ON t.category_id  = c.id AND t.locale = ?
              LEFT JOIN category_translation tf ON tf.category_id = c.id AND tf.locale = ?
              LEFT JOIN category_store cs ON cs.category_id = c.id AND cs.store_id = ?
             WHERE c.status = 'ACTIVE'
             ORDER BY name
            """,
            (rs, n) -> new NavigationRow(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getBoolean("visible"),
                rs.getObject("decision") == null ? null : rs.getBoolean("decision")),
            storeId, locale, fallbackLocale, storeId);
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
