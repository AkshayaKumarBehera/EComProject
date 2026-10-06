package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fashion.commerce.search.api.*;
import com.fashion.commerce.search.domain.FacetLabels;
import com.fashion.commerce.search.domain.HitPricing;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.*;

/**
 * The search port, over OpenSearch or Elasticsearch.
 *
 * <p>Answers exactly what {@code PostgresProductSearchService} answers — the
 * same integration suite runs against both — with the cluster doing the
 * matching, filtering, sorting and counting. Prices and facet labels are
 * resolved by the same shared components either way.
 *
 * <p>When the cluster cannot answer, search says so (503) rather than
 * returning nothing: an empty result reads as "we do not sell that", which is
 * a false statement about the catalogue made to every shopper while the
 * cluster is down.
 */
public class EngineProductSearchService implements ProductSearchService {

    private final SearchEngineClient client;
    private final EngineQueries queries;
    private final HitPricing pricing;
    private final FacetLabels facetLabels;
    private final JdbcTemplate jdbc;

    public EngineProductSearchService(SearchEngineClient client, EngineQueries queries,
                                      HitPricing pricing, FacetLabels facetLabels, JdbcTemplate jdbc) {
        this.client = client;
        this.queries = queries;
        this.pricing = pricing;
        this.facetLabels = facetLabels;
        this.jdbc = jdbc;
    }

    @Override
    public SearchResult search(SearchQuery query) {
        try {
            List<UUID> withdrawn = withdrawnIn(query.marketId());
            JsonNode response = client.search(queries.search(query, withdrawn), "search");

            long total = total(response.path("hits").path("total"));
            List<SearchHit> hits = new ArrayList<>();
            for (JsonNode hit : response.path("hits").path("hits")) {
                pricing.priced(hit(hit.path("_source")), query).ifPresent(hits::add);
            }

            List<String> codes = facetCodes(response.path("aggregations").path("present"));
            Map<String, List<FacetLabels.Count>> counts = codes.isEmpty() ? Map.of()
                : facetCounts(client.search(queries.facets(query, withdrawn, codes), "facets"), codes);

            // Only offered when nothing was found.
            String didYouMean = total == 0 && query.hasText() ? didYouMean(query) : null;

            return new SearchResult(hits,
                facetLabels.assemble(codes, code -> counts.getOrDefault(code, List.of()),
                    query::selected),
                total, query.page(), query.size(), query.sort(), didYouMean);
        } catch (SearchEngineUnavailableException e) {
            throw unavailable(e);
        }
    }

    @Override
    public List<Suggestion> suggest(UUID storeId, String term, int max) {
        if (term == null || term.isBlank()) return List.of();
        String trimmed = term.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        int limit = Math.min(Math.max(max, 1), 25);
        try {
            JsonNode buckets = client.search(queries.suggest(storeId, trimmed, Math.min(limit * 8, 200)),
                    "suggest")
                .path("aggregations").path("phrases").path("matching").path("values").path("buckets");

            record Candidate(String value, long hits, String imageUrl, boolean prefix, double closeness) {}
            List<Candidate> candidates = new ArrayList<>();
            for (JsonNode bucket : buckets) {
                String value = bucket.path("key").asText();
                String valueLower = value.toLowerCase(Locale.ROOT);
                double closeness = Trigrams.similarity(valueLower, lower);
                // PostgreSQL's own admission rule: contains the term, or is close to it.
                if (!valueLower.contains(lower) && closeness <= 0.25) continue;
                JsonNode products = bucket.path("products");
                JsonNode cover = products.path("cover").path("hits").path("hits");
                String image = cover.isEmpty() ? null : text(cover.get(0).path("_source"), "imageUrl");
                candidates.add(new Candidate(value, products.path("doc_count").asLong(), image,
                    valueLower.startsWith(lower), closeness));
            }
            // PostgreSQL: ORDER BY is_prefix DESC, closeness DESC, hits DESC, value
            return candidates.stream()
                .sorted(Comparator.comparing(Candidate::prefix).reversed()
                    .thenComparing(Comparator.comparingDouble(Candidate::closeness).reversed())
                    .thenComparing(Comparator.comparingLong(Candidate::hits).reversed())
                    .thenComparing(Candidate::value))
                .limit(limit)
                .map(c -> new Suggestion(c.value(), c.hits(), c.imageUrl()))
                .toList();
        } catch (SearchEngineUnavailableException e) {
            throw unavailable(e);
        }
    }

    // ----------------------------------------------------------------- detail

    /**
     * Products withdrawn in the shopper's market, read live as PostgreSQL does
     * — a withdrawal is rare and the set small, so filtering at query time keeps
     * one document per product rather than one per market.
     */
    private List<UUID> withdrawnIn(UUID marketId) {
        if (marketId == null) return List.of();
        return jdbc.queryForList(
            "SELECT product_id FROM product_market WHERE market_id = ? AND NOT available",
            UUID.class, marketId);
    }

    /** Attribute facets in name order, then the virtual ones — PostgreSQL's rail order. */
    private List<String> facetCodes(JsonNode present) {
        List<String> codes = new ArrayList<>();
        for (JsonNode bucket : present.path("keys").path("buckets")) {
            String code = bucket.path("key").asText();
            if (EngineQueries.validAttributeCode(code)) codes.add(code);
        }
        Collections.sort(codes);
        for (String code : EngineQueries.virtualCodes()) {
            if (present.path("has_" + code).path("doc_count").asLong() > 0) codes.add(code);
        }
        return codes;
    }

    private Map<String, List<FacetLabels.Count>> facetCounts(JsonNode response, List<String> codes) {
        Map<String, List<FacetLabels.Count>> counts = new HashMap<>();
        JsonNode aggregations = response.path("aggregations");
        for (int i = 0; i < codes.size(); i++) {
            String code = codes.get(i);
            boolean labelled = EngineQueries.LABELLED_FIELDS.containsKey(code);
            List<FacetLabels.Count> values = new ArrayList<>();
            for (JsonNode bucket : aggregations.path("f" + i).path("v").path("buckets")) {
                String key = bucket.path("key").asText();
                long n = bucket.path("doc_count").asLong();
                if (labelled) {
                    int cut = key.indexOf(EngineDocuments.LABEL_SEPARATOR);
                    values.add(cut < 0 ? new FacetLabels.Count(key, n, null)
                        : new FacetLabels.Count(key.substring(0, cut), n, key.substring(cut + 1)));
                } else {
                    values.add(new FacetLabels.Count(key, n, null));
                }
            }
            counts.put(code, values);
        }
        return counts;
    }

    private String didYouMean(SearchQuery query) {
        JsonNode hits = client.search(queries.didYouMean(query), "did-you-mean")
            .path("hits").path("hits");
        return hits.isEmpty() ? null : text(hits.get(0).path("_source"), "name");
    }

    private static SearchHit hit(JsonNode s) {
        List<String> swatches = new ArrayList<>();
        s.path("swatches").forEach(v -> swatches.add(v.asText()));
        BigDecimal from = decimal(s, "priceFrom");
        BigDecimal to = decimal(s, "priceTo");
        return new SearchHit(UUID.fromString(s.path("productId").asText()), text(s, "code"),
            text(s, "name"), text(s, "brand"), text(s, "imageUrl"), swatches, from, to,
            decimal(s, "highestMrp"), from != null && to != null && from.compareTo(to) != 0,
            decimal(s, "rating"), s.path("reviewCount").asInt(0), s.path("inStock").asBoolean(false));
    }

    /** {@code hits.total} is an object with track_total_hits, a bare number on older nodes. */
    private static long total(JsonNode total) {
        return total.isNumber() ? total.asLong() : total.path("value").asLong(0);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isNumber() ? value.decimalValue() : null;
    }

    private static BusinessException unavailable(SearchEngineUnavailableException e) {
        return new BusinessException("search.unavailable", HttpStatus.SERVICE_UNAVAILABLE,
            "Search is temporarily unavailable. Please try again shortly.");
    }
}
