package com.fashion.commerce.search.persistence;

import com.fashion.commerce.search.api.SearchHit;
import com.fashion.commerce.search.api.SearchQuery;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.*;

/**
 * Reads the index.
 *
 * <p>Every clause here has a direct Elasticsearch equivalent, and that is
 * deliberate: {@code @>} containment is a {@code terms} filter, the tsvector
 * match is a {@code match} query, trigram similarity is fuzziness, and the facet
 * aggregation is a {@code terms} aggregation. Writing the PostgreSQL adapter in
 * that shape is what keeps the later port a translation rather than a redesign.
 */
@Repository
public class SearchQueryRepository {

    /**
     * Below this, trigram similarity returns noise; above it, genuine
     * misspellings stop matching. 0.3 is PostgreSQL's own default and holds up
     * for the transliteration variance this catalogue sees.
     */
    private static final double FUZZY_THRESHOLD = 0.3;

    /**
     * Facets whose values live at their own top-level document key rather than
     * nested under {@code 'attributes'} — the Tier-1 variant axes and the
     * structural groupings, none of which is a merchandiser-defined EAV
     * attribute the way fabric or occasion are. Keyed by the facet code a
     * filter/URL uses; valued by the document key it reads.
     *
     * <p>Plural facet codes deliberately: {@code size} and {@code category}
     * are already taken — {@code size} is the page-size parameter and
     * {@code category} is the single hard-scoping category code — and a
     * facet selection landing on either would either 400 trying to parse a
     * size code as an integer, or silently narrow the whole listing to one
     * category instead of adding a checkbox filter.
     */
    private static final Map<String, String> VIRTUAL_FACETS = new LinkedHashMap<>();
    static {
        VIRTUAL_FACETS.put("sizes", "sizes");
        VIRTUAL_FACETS.put("colors", "swatches");
        VIRTUAL_FACETS.put("categories", "categories");
        VIRTUAL_FACETS.put("collections", "collections");
    }

    /** Virtual facets that also carry a parallel display-name array, for a
     *  facet value's label rather than its raw code. */
    private static final Map<String, String> VIRTUAL_FACET_NAMES = Map.of(
        "categories", "categoryNames", "collections", "collectionNames");

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    private static final String CONTEXT_FROM = """
         FROM search_document d
         LEFT JOIN search_price_projection sp
           ON sp.product_id = d.product_id AND sp.store_id = d.store_id
          AND sp.website_market_id IS NOT DISTINCT FROM ?
          AND sp.market_id IS NOT DISTINCT FROM ? AND sp.currency = ?
        """;

    public SearchQueryRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** A WHERE clause and the parameters it expects, kept together. */
    private record Where(String sql, List<Object> params) {}

    private List<Object> contextParams(SearchQuery query) {
        List<Object> params = new ArrayList<>(3);
        params.add(query.websiteMarketId());
        params.add(query.marketId());
        params.add(query.currency());
        return params;
    }

    private Object[] params(SearchQuery query, List<Object> tail) {
        List<Object> all = new ArrayList<>(contextParams(query));
        all.addAll(tail);
        return all.toArray();
    }

    private String priceFrom(SearchQuery query) {
        return query.websiteMarketId() != null ? "sp.price_from" : "d.price_from";
    }

    private String priceTo(SearchQuery query) {
        return query.websiteMarketId() != null ? "sp.price_to" : "d.price_to";
    }

    private String highestMrp(SearchQuery query) {
        return query.websiteMarketId() != null ? "sp.highest_mrp" : "d.highest_mrp";
    }

    /**
     * Built by concatenation rather than {@code String.formatted}, because the
     * fragment contains a literal {@code %} — the trigram operator — and a
     * format call would read it as a specifier and fail at runtime.
     */
    private Where where(SearchQuery query) {
        StringBuilder sql = new StringBuilder(" WHERE d.store_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(query.storeId());

        // Products withdrawn in the shopper's market leave the results, their
        // count and their facet counts together, because every one of those is
        // built from this single WHERE.
        //
        // Filtered at query time rather than indexed per market: a document per
        // (product, market) multiplies the index by the number of markets and
        // has to be rebuilt whenever a withdrawal changes, while a withdrawal is
        // rare and the set of withdrawn products is small.
        //
        // No null guard: a null market matches no product_market row, so NOT
        // EXISTS is true for every document and the predicate filters nothing.
        sql.append(" AND NOT EXISTS (SELECT 1 FROM product_market pm"
                 + " WHERE pm.product_id = d.product_id AND pm.market_id = ?"
                 + " AND NOT pm.available)");
        params.add(query.marketId());

        if (query.categoryCode() != null) {
            // Ancestors were flattened at index time, so filtering to "Women"
            // matches a kurta pinned only to "Kurtas" without a recursive query.
            // jsonb_exists rather than the `?` operator: PostgreSQL's JDBC driver
            // treats every `?` as a bind placeholder, so the operator form binds
            // the wrong number of parameters and fails at execution.
            sql.append(" AND jsonb_exists(d.document -> 'categories', ?)");
            params.add(query.categoryCode());
        }

        // OR within a facet, AND across facets: ticking two fabrics means
        // "either", and no garment is cotton and linen at once. A virtual facet
        // (size/color/category/collection) reads its own top-level document
        // key instead of 'attributes'; the key is one of four fixed constants
        // this class controls, never the request's own facet code, so
        // splicing it into the SQL text is not an injection risk.
        query.attributes().forEach((code, values) -> {
            if (values.isEmpty()) return;
            String virtualKey = VIRTUAL_FACETS.get(code);
            String path = virtualKey != null
                ? "d.document -> '" + virtualKey + "'"
                : "d.document -> 'attributes' -> ?";
            sql.append(" AND EXISTS (SELECT 1 FROM jsonb_array_elements_text(")
               .append("COALESCE(").append(path).append(", '[]'::jsonb)) AS v(value)")
               .append(" WHERE v.value = ANY(?))");
            if (virtualKey == null) params.add(code);
            params.add(values.toArray(String[]::new));
        });

        if (query.websiteMarketId() != null) sql.append(" AND sp.price_from IS NOT NULL");
        if (query.priceMin() != null) { sql.append(" AND ").append(priceFrom(query)).append(" >= ?"); params.add(query.priceMin()); }
        if (query.priceMax() != null) { sql.append(" AND ").append(priceFrom(query)).append(" <= ?"); params.add(query.priceMax()); }
        if (query.minDiscountPercent() != null) {
            // Guarded against a missing or non-positive MRP: a product with no
            // "was" price has no discount to compute, and must never read as
            // 100% off just because the denominator is null.
            sql.append(" AND ").append(highestMrp(query)).append(" IS NOT NULL AND ")
               .append(highestMrp(query)).append(" > 0")
               .append(" AND (").append(highestMrp(query)).append(" - ")
               .append(priceFrom(query)).append(") * 100 / ")
               .append(highestMrp(query)).append(" >= ?");
            params.add(query.minDiscountPercent());
        }
        if (Boolean.TRUE.equals(query.inStockOnly())) sql.append(" AND d.in_stock");

        if (query.hasText()) {
            // Two chances to match: the tsvector for words, trigram similarity
            // for the spellings that are not words. Indian fashion vocabulary
            // needs both — chikankari has half a dozen transliterations.
            // The `%` operator rather than `similarity(...) > threshold`, and the
            // difference is not cosmetic: a function call in an OR branch cannot
            // use the trigram index, so the planner falls back to a sequential
            // scan for the whole predicate — and a single request runs this
            // predicate six times, once for the count, once for the page and once
            // per facet. With `%` both branches are index scans under a BitmapOr.
            // The threshold is pg_trgm.similarity_threshold, set per session.
            sql.append(" AND (d.text_search @@ plainto_tsquery('english', unaccent(?))")
               .append(" OR d.text_fuzzy % ?)");
            params.add(query.text());
            params.add(query.text().toLowerCase(Locale.ROOT));
        }
        return new Where(sql.toString(), params);
    }

    public long count(SearchQuery query) {
        Where where = where(query);
        Long total = jdbc.queryForObject(
            "SELECT count(*)" + CONTEXT_FROM + where.sql(),
            Long.class, params(query, where.params()));
        return total == null ? 0 : total;
    }

    public List<SearchHit> hits(SearchQuery query) {
        Where where = where(query);
        List<Object> params = new ArrayList<>(where.params());

        String order = switch (query.sort()) {
            case "price_asc"  -> priceFrom(query) + " ASC, d.product_id";
            case "price_desc" -> priceFrom(query) + " DESC, d.product_id";
            case "rating"     -> "d.rating DESC NULLS LAST, d.review_count DESC, d.product_id";
            case "name"       -> "d.name ASC, d.product_id";
            // Relevance means nothing without a query to be relevant to — a
            // category browse asking for "relevance" gets the same rating-led
            // order as an explicit sort=rating would, rather than a rank
            // computed against text that was never sent.
            case "relevance"  -> query.hasText() ? null
                                 : "d.rating DESC NULLS LAST, d.review_count DESC, d.product_id";
            default           -> "d.product_created_at DESC, d.product_id";
        };

        String relevance = "";
        if (order == null) {
            // Rank on the tsvector, fall back to trigram closeness, and break
            // ties by rating. Without the tie-break every zero-score row orders
            // arbitrarily and paging shuffles.
            relevance = ", ts_rank(d.text_search, plainto_tsquery('english', unaccent(?)))"
                      + " AS rank, similarity(d.text_fuzzy, ?) AS closeness";
            params.add(query.text());
            params.add(query.text().toLowerCase(Locale.ROOT));
            order = "rank DESC, closeness DESC, d.rating DESC NULLS LAST, d.product_id";
        }

        // Parameters are positional, so the relevance projection has to be spliced
        // in before the WHERE clause's own — hence rebuilding the list rather than
        // appending.
        List<Object> ordered = new ArrayList<>();
        if (!relevance.isEmpty()) {
            ordered.add(params.get(params.size() - 2));
            ordered.add(params.get(params.size() - 1));
            ordered.addAll(contextParams(query));
            ordered.addAll(where.params());
        } else {
            ordered.addAll(contextParams(query));
            ordered.addAll(where.params());
        }
        ordered.add(query.size());
        ordered.add(query.page() * query.size());

        return jdbc.query(
            "SELECT d.product_id, d.code, d.name, d.brand, d.image_url, d.document,"
          + "       " + priceFrom(query) + " AS price_from, " + priceTo(query) + " AS price_to, "
          + highestMrp(query) + " AS highest_mrp, d.rating, d.review_count,"
          + "       d.in_stock" + relevance
          + CONTEXT_FROM + where.sql()
          + " ORDER BY " + order
          + " LIMIT ? OFFSET ?",
            (rs, n) -> {
                JsonNode doc = read(rs.getString("document"));
                List<String> swatches = new ArrayList<>();
                doc.path("swatches").forEach(v -> swatches.add(v.asText()));
                BigDecimal from = rs.getBigDecimal("price_from");
                BigDecimal to = rs.getBigDecimal("price_to");
                return new SearchHit(rs.getObject("product_id", UUID.class), rs.getString("code"),
                    rs.getString("name"), rs.getString("brand"), rs.getString("image_url"),
                    swatches, from, to, rs.getBigDecimal("highest_mrp"),
                    from != null && to != null && from.compareTo(to) != 0,
                    rs.getBigDecimal("rating"), rs.getInt("review_count"),
                    rs.getBoolean("in_stock"));
            },
            ordered.toArray());
    }

    /**
     * One facet row: the attribute, the value, how many results carry it, and
     * — only for a facet backed by a parallel name array, like category or
     * collection — its display label. Null for everything else; those resolve
     * their label separately, against {@code AttributeLabels}.
     */
    public record FacetCount(String attributeCode, String optionCode, long count, String optionLabel) {
        public FacetCount(String attributeCode, String optionCode, long count) {
            this(attributeCode, optionCode, count, null);
        }
    }

    /**
     * Counts for one attribute over the result set the other filters describe.
     *
     * <p>The caller passes a query with this attribute's own selection removed.
     * Counting with it included collapses the facet to the value already chosen
     * and the customer can never widen it.
     */
    public List<FacetCount> facetCounts(SearchQuery queryWithoutThisFacet, String attributeCode) {
        Where where = where(queryWithoutThisFacet);
        String nameKey = VIRTUAL_FACET_NAMES.get(attributeCode);
        String virtualKey = VIRTUAL_FACETS.get(attributeCode);

        // Category and collection carry a parallel name array in the document
        // (codes are what a filter and a URL use; names are what a customer
        // reads), zipped back together here by array position.
        if (nameKey != null) {
            return jdbc.query(
                "SELECT vc.value AS option_code, vn.value AS option_label, count(*) AS n"
              + CONTEXT_FROM + ","
              + "       LATERAL jsonb_array_elements_text(COALESCE(d.document -> '" + virtualKey
              + "', '[]'::jsonb)) WITH ORDINALITY AS vc(value, ord)"
              + "  JOIN LATERAL jsonb_array_elements_text(COALESCE(d.document -> '" + nameKey
              + "', '[]'::jsonb)) WITH ORDINALITY AS vn(value, ord) ON vn.ord = vc.ord"
              + where.sql()
              + " GROUP BY vc.value, vn.value ORDER BY n DESC, vc.value",
                (rs, n) -> new FacetCount(attributeCode, rs.getString("option_code"),
                    rs.getLong("n"), rs.getString("option_label")),
                params(queryWithoutThisFacet, where.params()));
        }

        // Size and colour have no separate name array — the code is what is
        // shown, same as any Tier-3 attribute value with no translation row.
        if (virtualKey != null) {
            return jdbc.query(
                "SELECT value AS option_code, count(*) AS n"
              + CONTEXT_FROM + ","
              + "       LATERAL jsonb_array_elements_text("
              + "           COALESCE(d.document -> '" + virtualKey + "', '[]'::jsonb)) AS t(value)"
              + where.sql()
              + " GROUP BY value ORDER BY n DESC, value",
                (rs, n) -> new FacetCount(attributeCode, rs.getString("option_code"), rs.getLong("n")),
                params(queryWithoutThisFacet, where.params()));
        }

        List<Object> params = new ArrayList<>(where.params());
        params.add(attributeCode);

        return jdbc.query(
            "SELECT value AS option_code, count(*) AS n"
          + CONTEXT_FROM + ","
          + "       LATERAL jsonb_array_elements_text("
          + "           COALESCE(d.document -> 'attributes' -> ?, '[]'::jsonb)) AS t(value)"
          + where.sql()
          + " GROUP BY value ORDER BY n DESC, value",
            (rs, n) -> new FacetCount(attributeCode, rs.getString("option_code"),
                rs.getLong("n")),
            spliceAttributeAfterContext(queryWithoutThisFacet, attributeCode, where.params()));
    }

    /** The facetable attributes actually present in this result set, real and virtual alike. */
    public List<String> facetableAttributes(SearchQuery query) {
        Where where = where(query);
        List<String> codes = new ArrayList<>(jdbc.queryForList(
            "SELECT DISTINCT t.key"
          + CONTEXT_FROM + ","
          + "       LATERAL jsonb_each(COALESCE(d.document -> 'attributes', '{}'::jsonb)) AS t"
          + where.sql()
          + " ORDER BY t.key", String.class, params(query, where.params())));

        VIRTUAL_FACETS.forEach((code, jsonKey) -> {
            if (anyNonEmpty(query, where, jsonKey)) codes.add(code);
        });
        return codes;
    }

    private boolean anyNonEmpty(SearchQuery query, Where where, String jsonKey) {
        Boolean exists = jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1" + CONTEXT_FROM + where.sql()
          + " AND jsonb_array_length(COALESCE(d.document -> '" + jsonKey + "', '[]'::jsonb)) > 0)",
            Boolean.class, params(query, where.params()));
        return Boolean.TRUE.equals(exists);
    }

    private Object[] spliceAttributeAfterContext(SearchQuery query, String attributeCode,
                                                  List<Object> whereParams) {
        List<Object> params = new ArrayList<>(contextParams(query));
        params.add(attributeCode);
        params.addAll(whereParams);
        return params.toArray();
    }

    /**
     * The closest indexed name to a query that found nothing.
     *
     * <p>Only offered when the search returned no results — suggesting an
     * alternative to someone who already has what they asked for is noise.
     */
    public Optional<String> didYouMean(UUID storeId, String text) {
        return jdbc.queryForList("""
            SELECT d.name FROM search_document d
             WHERE d.store_id = ? AND similarity(d.text_fuzzy, ?) > 0.15
             ORDER BY similarity(d.text_fuzzy, ?) DESC LIMIT 1
            """, String.class, storeId, text.toLowerCase(Locale.ROOT),
            text.toLowerCase(Locale.ROOT)).stream().findFirst();
    }

    /**
     * Typeahead candidates drawn from what is actually in the index.
     *
     * <p>Suggestions come from product names, brands and category names rather
     * than from a hand-curated list, because a curated list goes stale the first
     * time merchandising adds a range and nobody remembers to update it.
     *
     * <p>Ranked prefix-first: someone typing "chik" means "Chikankari", and
     * ordering by trigram similarity alone would put a coincidental near-match
     * above the word they were plainly reaching for.
     *
     * <p>Each row also carries one representative product image. A phrase like
     * "Kurtas" or a brand name spans many products, so {@code image_url} is not
     * a column a {@code GROUP BY value} can just keep — {@code cover} below
     * picks the best-rated, most-reviewed, then newest product behind each
     * matched phrase, scoped to only the phrases that survived matching rather
     * than every phrase in the catalogue.
     */
    public List<Object[]> suggestions(UUID storeId, String term, int max) {
        String lower = term.toLowerCase(Locale.ROOT);
        return jdbc.query("""
            WITH phrases AS (
              SELECT d.name AS value, d.product_id, d.image_url, d.rating,
                     d.review_count, d.product_created_at
                FROM search_document d WHERE d.store_id = ?
              UNION ALL
              SELECT d.brand, d.product_id, d.image_url, d.rating,
                     d.review_count, d.product_created_at
                FROM search_document d
               WHERE d.store_id = ? AND d.brand IS NOT NULL
              UNION ALL
              SELECT t.value, d.product_id, d.image_url, d.rating,
                     d.review_count, d.product_created_at
                FROM search_document d,
                     LATERAL jsonb_array_elements_text(
                         COALESCE(d.document -> 'categoryNames', '[]'::jsonb)) AS t(value)
               WHERE d.store_id = ?
            ),
            counts AS (
              SELECT value, count(DISTINCT product_id) AS hits,
                     (lower(value) LIKE ? || '%') AS is_prefix,
                     similarity(lower(value), ?) AS closeness
                FROM phrases
               WHERE lower(value) LIKE '%' || ? || '%' OR similarity(lower(value), ?) > 0.25
               GROUP BY value
            ),
            cover AS (
              SELECT DISTINCT ON (value) value, image_url
                FROM phrases
               WHERE value IN (SELECT value FROM counts)
               ORDER BY value, rating DESC NULLS LAST, review_count DESC,
                        product_created_at DESC
            )
            SELECT counts.value AS value, counts.hits AS hits, cover.image_url AS image_url
              FROM counts
              JOIN cover ON cover.value = counts.value
             ORDER BY counts.is_prefix DESC, counts.closeness DESC, counts.hits DESC, counts.value
             LIMIT ?
            """,
            (rs, n) -> new Object[]{rs.getString("value"), rs.getLong("hits"), rs.getString("image_url")},
            storeId, storeId, storeId, lower, lower, lower, lower, max);
    }

    private Object[] spliceAttributeFirst(List<Object> withAttributeLast, List<Object> whereParams) {
        // The LATERAL join's parameter appears before the WHERE clause in the SQL,
        // and JDBC binds positionally.
        List<Object> ordered = new ArrayList<>();
        ordered.add(withAttributeLast.get(withAttributeLast.size() - 1));
        ordered.addAll(whereParams);
        return ordered.toArray();
    }

    private JsonNode read(String payload) {
        try {
            return json.readTree(payload);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Unreadable search document", e);
        }
    }
}
