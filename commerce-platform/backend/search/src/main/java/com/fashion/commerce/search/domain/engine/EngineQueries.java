package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fashion.commerce.search.api.SearchQuery;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * {@link SearchQuery} as an OpenSearch/Elasticsearch request body.
 *
 * <p>Each clause is the cluster form of one in {@code SearchQueryRepository},
 * and the same tests hold both to the same results:
 *
 * <pre>
 *   PostgreSQL                               cluster
 *   d.store_id = ?                           term storeId
 *   NOT EXISTS product_market … NOT available must_not terms productId (read live)
 *   jsonb_exists(categories, ?)              term categories
 *   value = ANY(?) per attribute             terms attributes.&lt;code&gt;, in post_filter
 *   sp.* via search_price_projection         nested marketPrices
 *   text_search @@ plainto_tsquery           match searchText, operator and
 *   text_fuzzy % ? (trigram)                 match fuzzyText, fuzziness AUTO
 *   one facet query per attribute            one filter aggregation per attribute
 * </pre>
 *
 * <p>Attribute filters go in {@code post_filter} rather than the query so the
 * facet aggregations can each drop their own selection — the rule that keeps
 * a facet widenable.
 */
final class EngineQueries {

    /** Facet code → the document field it filters and counts on. */
    static final Map<String, String> VIRTUAL_FIELDS = new LinkedHashMap<>();
    static {
        VIRTUAL_FIELDS.put("sizes", "sizes");
        VIRTUAL_FIELDS.put("colors", "swatches");
        VIRTUAL_FIELDS.put("categories", "categories");
        VIRTUAL_FIELDS.put("collections", "collections");
    }

    /** Facets counted on code+label pairs, so a value carries its own display name. */
    static final Map<String, String> LABELLED_FIELDS = Map.of(
        "categories", "categoryLabels", "collections", "collectionLabels");

    /**
     * What an attribute code may look like. A code is spliced into a field
     * name, so anything else is never sent — it matches nothing instead, which
     * is also what PostgreSQL answers for an attribute no product has.
     */
    private static final Pattern ATTRIBUTE_CODE = Pattern.compile("^[A-Za-z0-9_-]{1,100}$");

    private static final List<String> HIT_FIELDS = List.of("productId", "code", "name", "brand",
        "imageUrl", "swatches", "priceFrom", "priceTo", "highestMrp", "rating", "reviewCount",
        "inStock");

    private final ObjectMapper json;

    EngineQueries(ObjectMapper json) { this.json = json; }

    // ----------------------------------------------------------------- search

    /** The page of hits, the total, and which facets the result has. */
    ObjectNode search(SearchQuery q, Collection<UUID> withdrawn) {
        ObjectNode body = json.createObjectNode();
        body.set("query", base(q, withdrawn));
        body.set("post_filter", facetFilter(q, null));
        body.put("from", q.page() * q.size());
        body.put("size", q.size());
        body.put("track_total_hits", true);
        body.set("sort", sort(q));
        ArrayNode source = body.putArray("_source");
        HIT_FIELDS.forEach(source::add);

        // Which facets the filtered result has: attribute keys, plus the
        // virtual facets any result carries a value for.
        ObjectNode present = body.putObject("aggs").putObject("present");
        present.set("filter", facetFilter(q, null));
        ObjectNode aggs = present.putObject("aggs");
        aggs.putObject("keys").putObject("terms").put("field", "attributeKeys").put("size", 500);
        VIRTUAL_FIELDS.forEach((code, field) ->
            aggs.putObject("has_" + code).putObject("filter").putObject("exists").put("field", field));
        return body;
    }

    /** One aggregation per facet, each with its own selection left out. */
    ObjectNode facets(SearchQuery q, Collection<UUID> withdrawn, List<String> codes) {
        ObjectNode body = json.createObjectNode();
        body.set("query", base(q, withdrawn));
        body.put("size", 0);
        ObjectNode aggs = body.putObject("aggs");
        for (int i = 0; i < codes.size(); i++) {
            String code = codes.get(i);
            ObjectNode facet = aggs.putObject("f" + i);
            facet.set("filter", facetFilter(q, code));
            ObjectNode terms = facet.putObject("aggs").putObject("v").putObject("terms");
            terms.put("field", countField(code));
            terms.put("size", 1000);
            // PostgreSQL: ORDER BY n DESC, value
            ArrayNode order = terms.putArray("order");
            order.addObject().put("_count", "desc");
            order.addObject().put("_key", "asc");
        }
        return body;
    }

    /** The closest name in the store, for a search that found nothing. */
    ObjectNode didYouMean(SearchQuery q) {
        ObjectNode body = json.createObjectNode();
        ObjectNode bool = body.putObject("query").putObject("bool");
        bool.putArray("filter").addObject().putObject("term").put("storeId", q.storeId().toString());
        bool.putArray("must").addObject().putObject("match").putObject("fuzzyText")
            .put("query", q.text()).put("fuzziness", "AUTO").put("operator", "or");
        body.put("size", 1);
        body.putArray("_source").add("name");
        return body;
    }

    /**
     * Typeahead candidates: phrases that contain the term, or are close to it.
     * Ranking happens afterwards, exactly as PostgreSQL ranks them.
     */
    ObjectNode suggest(UUID storeId, String term, int candidates) {
        String lower = term.toLowerCase(Locale.ROOT);
        ObjectNode body = json.createObjectNode();
        body.put("size", 0);
        body.putObject("query").putObject("term").put("storeId", storeId.toString());

        ObjectNode phrases = body.putObject("aggs").putObject("phrases");
        phrases.putObject("nested").put("path", "phrases");
        ObjectNode matching = phrases.putObject("aggs").putObject("matching");
        ObjectNode should = matching.putObject("filter").putObject("bool");
        ArrayNode any = should.putArray("should");
        // Wildcard metacharacters stripped, not escaped: a shopper typing "*"
        // means nothing by it, and an escaped one would match nothing anyway.
        any.addObject().putObject("wildcard").putObject("phrases.value.lower")
            .put("value", "*" + lower.replace("*", "").replace("?", "") + "*");
        any.addObject().putObject("match").putObject("phrases.value.text")
            .put("query", term).put("fuzziness", "AUTO");
        any.addObject().putObject("match").putObject("phrases.value.prefix").put("query", term);
        should.put("minimum_should_match", 1);

        ObjectNode values = matching.putObject("aggs").putObject("values");
        values.putObject("terms").put("field", "phrases.value").put("size", candidates);
        ObjectNode products = values.putObject("aggs").putObject("products");
        products.putObject("reverse_nested");
        ObjectNode cover = products.putObject("aggs").putObject("cover").putObject("top_hits");
        cover.put("size", 1);
        ArrayNode coverSort = cover.putArray("sort");
        coverSort.addObject().putObject("rating").put("order", "desc").put("missing", "_last");
        coverSort.addObject().putObject("reviewCount").put("order", "desc");
        coverSort.addObject().putObject("productCreatedAt").put("order", "desc");
        cover.putArray("_source").add("imageUrl");
        return body;
    }

    // ---------------------------------------------------------------- clauses

    /** Everything but the attribute filters: those are per-facet, in post_filter. */
    private ObjectNode base(SearchQuery q, Collection<UUID> withdrawn) {
        ObjectNode query = json.createObjectNode();
        ObjectNode bool = query.putObject("bool");
        ArrayNode filter = bool.putArray("filter");
        filter.addObject().putObject("term").put("storeId", q.storeId().toString());

        if (!withdrawn.isEmpty()) {
            ArrayNode ids = bool.putArray("must_not").addObject().putObject("terms").putArray("productId");
            withdrawn.forEach(id -> ids.add(id.toString()));
        }
        if (q.categoryCode() != null) {
            filter.addObject().putObject("term").put("categories", q.categoryCode());
        }
        if (Boolean.TRUE.equals(q.inStockOnly())) {
            filter.addObject().putObject("term").put("inStock", true);
        }

        if (q.websiteMarketId() != null) {
            // The market's own price row must exist — an unpriced product is not
            // sellable there — and price filters apply to that row, not to the
            // store-wide figure.
            ObjectNode nested = filter.addObject().putObject("nested");
            nested.put("path", "marketPrices");
            ObjectNode inner = nested.putObject("query").putObject("bool");
            ArrayNode clauses = inner.putArray("filter");
            marketContext(clauses, q);
            priceRanges(clauses, q, "marketPrices.");
        } else {
            priceRanges(filter, q, "");
        }

        if (q.hasText()) {
            ObjectNode text = bool.putArray("must").addObject().putObject("bool");
            ArrayNode either = text.putArray("should");
            // plainto_tsquery: every word must match, after stemming.
            either.addObject().putObject("match").putObject("searchText")
                .put("query", q.text()).put("operator", "and");
            // The trigram branch: spellings that are not the indexed words.
            // AUTO:6,9 rather than AUTO: words under six letters must match
            // exactly, one edit from six, two from nine. Plain AUTO allows an
            // edit from three letters, which made "kurta" find every "kurti"
            // — a match PostgreSQL's trigram threshold never makes, and the
            // engines are meant to return the same products.
            either.addObject().putObject("match").putObject("fuzzyText")
                .put("query", q.text()).put("operator", "and")
                .put("fuzziness", "AUTO:6,9").put("prefix_length", 1);
            text.put("minimum_should_match", 1);
        }
        return query;
    }

    private void marketContext(ArrayNode clauses, SearchQuery q) {
        clauses.addObject().putObject("term")
            .put("marketPrices.websiteMarketId", q.websiteMarketId().toString());
        if (q.marketId() == null) {
            // IS NOT DISTINCT FROM NULL
            clauses.addObject().putObject("bool").putObject("must_not")
                .putObject("exists").put("field", "marketPrices.marketId");
        } else {
            clauses.addObject().putObject("term").put("marketPrices.marketId", q.marketId().toString());
        }
        clauses.addObject().putObject("term").put("marketPrices.currency", q.currency());
    }

    private void priceRanges(ArrayNode clauses, SearchQuery q, String prefix) {
        if (q.priceMin() != null || q.priceMax() != null) {
            ObjectNode range = clauses.addObject().putObject("range").putObject(prefix + "priceFrom");
            if (q.priceMin() != null) range.put("gte", q.priceMin());
            if (q.priceMax() != null) range.put("lte", q.priceMax());
        }
        if (q.minDiscountPercent() != null) {
            clauses.addObject().putObject("range").putObject(prefix + "discountPercent")
                .put("gte", q.minDiscountPercent());
        }
    }

    /**
     * The attribute selections, ANDed across attributes and ORed within one,
     * leaving out {@code except} — that facet's own count must not be narrowed
     * by its own selection.
     */
    private ObjectNode facetFilter(SearchQuery q, String except) {
        ObjectNode query = json.createObjectNode();
        ArrayNode filter = query.putObject("bool").putArray("filter");
        q.attributes().forEach((code, values) -> {
            if (values.isEmpty() || code.equals(except)) return;
            String field = VIRTUAL_FIELDS.get(code);
            if (field == null) {
                if (!ATTRIBUTE_CODE.matcher(code).matches()) {
                    filter.addObject().putObject("match_none");
                    return;
                }
                field = "attributes." + code;
            }
            ArrayNode terms = filter.addObject().putObject("terms").putArray(field);
            values.forEach(terms::add);
        });
        return query;
    }

    private static String countField(String code) {
        String labelled = LABELLED_FIELDS.get(code);
        if (labelled != null) return labelled;
        String virtual = VIRTUAL_FIELDS.get(code);
        return virtual != null ? virtual : "attributes." + code;
    }

    /** Whether a code read back from {@code attributeKeys} is safe to use as a field. */
    static boolean validAttributeCode(String code) {
        return ATTRIBUTE_CODE.matcher(code).matches();
    }

    // ------------------------------------------------------------------- sort

    private ArrayNode sort(SearchQuery q) {
        ArrayNode sort = json.createArrayNode();
        switch (q.sort()) {
            case "price_asc" -> price(sort, q, "asc");
            case "price_desc" -> price(sort, q, "desc");
            case "rating" -> byRating(sort);
            case "name" -> sort.addObject().putObject("name.sort").put("order", "asc");
            // Relevance means nothing without a query to be relevant to — a
            // category browse asking for it gets the rating-led order.
            case "relevance" -> {
                if (q.hasText()) {
                    sort.addObject().putObject("_score").put("order", "desc");
                    sort.addObject().putObject("rating").put("order", "desc").put("missing", "_last");
                } else {
                    byRating(sort);
                }
            }
            default -> sort.addObject().putObject("productCreatedAt").put("order", "desc");
        }
        // The tie-break PostgreSQL ends every ORDER BY with: without it, equal
        // rows order arbitrarily and paging shuffles.
        sort.addObject().putObject("productId").put("order", "asc");
        return sort;
    }

    private void byRating(ArrayNode sort) {
        sort.addObject().putObject("rating").put("order", "desc").put("missing", "_last");
        sort.addObject().putObject("reviewCount").put("order", "desc");
    }

    private void price(ArrayNode sort, SearchQuery q, String order) {
        if (q.websiteMarketId() == null) {
            sort.addObject().putObject("priceFrom").put("order", order);
            return;
        }
        ObjectNode field = sort.addObject().putObject("marketPrices.priceFrom");
        field.put("order", order);
        ObjectNode nested = field.putObject("nested");
        nested.put("path", "marketPrices");
        ArrayNode clauses = nested.putObject("filter").putObject("bool").putArray("filter");
        marketContext(clauses, q);
    }

    static Set<String> virtualCodes() { return VIRTUAL_FIELDS.keySet(); }
}
