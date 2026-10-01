package com.fashion.commerce.search.domain;

import com.fashion.commerce.catalog.api.AttributeLabels;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.pricing.api.PriceQuery;
import com.fashion.commerce.pricing.api.PriceRange;
import com.fashion.commerce.pricing.api.PriceRangeService;
import com.fashion.commerce.search.api.*;
import com.fashion.commerce.search.persistence.SearchQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.time.Instant;

/**
 * The search port, over PostgreSQL.
 *
 * <p>The first of two implementations. It serves text search, faceting and
 * sorting from a single denormalised table, which is enough for a catalogue in
 * the tens of thousands. When it stops being enough, an Elasticsearch adapter
 * implements the same interface against the same document and nothing above it
 * moves.
 */
@Service
class PostgresProductSearchService implements ProductSearchService {

    private final SearchQueryRepository index;
    private final AttributeLabels labels;
    private final ProductQueryService products;
    private final PriceRangeService prices;

    PostgresProductSearchService(SearchQueryRepository index, AttributeLabels labels,
                                 ProductQueryService products, PriceRangeService prices) {
        this.index = index;
        this.labels = labels;
        this.products = products;
        this.prices = prices;
    }

    @Override
    @Transactional(readOnly = true)
    public SearchResult search(SearchQuery query) {
        long total = index.count(query);
        List<SearchHit> hits = total == 0 ? List.of() : index.hits(query).stream()
            .map(hit -> priced(hit, query))
            .flatMap(Optional::stream)
            .toList();

        // Only offered when nothing was found. Suggesting an alternative to
        // someone who already has what they asked for is noise.
        String didYouMean = total == 0 && query.hasText()
            ? index.didYouMean(query.storeId(), query.text()).orElse(null)
            : null;

        return new SearchResult(hits, facets(query), total,
            query.page(), query.size(), query.sort(), didYouMean);
    }

    /**
     * Search documents own discovery fields, not the authoritative selling
     * amount. Resolve that amount under the live market/currency before a hit
     * leaves the service; an unpriced hit is not sellable in this context.
     */
    private Optional<SearchHit> priced(SearchHit hit, SearchQuery query) {
        PriceQuery template = new PriceQuery(null, hit.productId(), null, Set.of(),
            query.storeId(), query.marketId(), query.currency(), 1, Instant.now());
        return prices.rangeFor(template, products.sellableVariantIds(hit.code()))
            .map(range -> withPrice(hit, range));
    }

    private static SearchHit withPrice(SearchHit hit, PriceRange price) {
        return new SearchHit(hit.productId(), hit.code(), hit.name(), hit.brand(), hit.imageUrl(),
            hit.swatches(), price.from(), price.to(), price.highestMrp(), price.varies(),
            hit.rating(), hit.reviewCount(), hit.inStock());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Suggestion> suggest(UUID storeId, String term, int max) {
        if (term == null || term.isBlank()) return List.of();
        return index.suggestions(storeId, term.trim(), Math.min(Math.max(max, 1), 25)).stream()
            .map(row -> new Suggestion((String) row[0], ((Number) row[1]).longValue(), (String) row[2]))
            .toList();
    }

    /**
     * Display names for the virtual facets — size, colour, category and
     * collection. None of these has an {@code attribute_definition} row (they
     * are Tier-1 axes and structural groupings, not merchandiser-owned EAV
     * attributes), so there is no translation row for {@code labels} to find.
     */
    private static final Map<String, String> VIRTUAL_FACET_LABELS = Map.of(
        "sizes", "Size", "colors", "Colour", "categories", "Category", "collections", "Collection");

    /**
     * The facet rail beside the results.
     *
     * <p>One query per attribute, because each one's counts must exclude its own
     * selection. Grouping them into a single query would be faster and wrong —
     * every facet would collapse to the value already chosen.
     */
    private List<Facets> facets(SearchQuery query) {
        Map<String, String> attributeLabels = labels.attributeLabels(null);
        Map<String, String> optionLabels = labels.optionLabels(null);

        return index.facetableAttributes(query).stream()
            .map(code -> {
                Set<String> selected = query.selected(code);
                List<Facets.Value> values =
                    index.facetCounts(query.without(code), code).stream()
                        .map(c -> new Facets.Value(c.optionCode(),
                            // A zipped facet (category, collection) already
                            // carries its own label; everything else falls
                            // back to the translation table, then the raw code.
                            c.optionLabel() != null ? c.optionLabel()
                                : optionLabels.getOrDefault(code + "/" + c.optionCode(), c.optionCode()),
                            c.count(), selected.contains(c.optionCode())))
                        .toList();
                String name = VIRTUAL_FACET_LABELS.getOrDefault(code,
                    attributeLabels.getOrDefault(code, code));
                return new Facets(code, name, values);
            })
            // A facet every result shares narrows nothing: ticking it changes
            // the list not at all.
            .filter(facet -> facet.values().size() > 1)
            .toList();
    }
}
