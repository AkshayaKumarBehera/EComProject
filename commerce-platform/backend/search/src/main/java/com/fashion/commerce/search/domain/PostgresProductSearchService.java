package com.fashion.commerce.search.domain;

import com.fashion.commerce.search.api.*;
import com.fashion.commerce.search.persistence.SearchQueryRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * The search port, over PostgreSQL.
 *
 * <p>The default engine. It serves text search, faceting and sorting from a
 * single denormalised table, which is enough for a catalogue in the tens of
 * thousands. Beyond that, {@code commerce.search.engine=opensearch} or
 * {@code elasticsearch} selects the cluster adapter, which implements the same
 * interface against the same documents, and nothing above it moves.
 */
@Service
@ConditionalOnExpression("'${commerce.search.engine:postgres}'.toLowerCase() == 'postgres'")
class PostgresProductSearchService implements ProductSearchService {

    private final SearchQueryRepository index;
    private final FacetLabels facetLabels;
    private final HitPricing pricing;

    PostgresProductSearchService(SearchQueryRepository index, FacetLabels facetLabels,
                                 HitPricing pricing) {
        this.index = index;
        this.facetLabels = facetLabels;
        this.pricing = pricing;
    }

    @Override
    @Transactional(readOnly = true)
    public SearchResult search(SearchQuery query) {
        long total = index.count(query);
        List<SearchHit> hits = total == 0 ? List.of() : index.hits(query).stream()
            .map(hit -> pricing.priced(hit, query))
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

    @Override
    @Transactional(readOnly = true)
    public List<Suggestion> suggest(UUID storeId, String term, int max) {
        if (term == null || term.isBlank()) return List.of();
        return index.suggestions(storeId, term.trim(), Math.min(Math.max(max, 1), 25)).stream()
            .map(row -> new Suggestion((String) row[0], ((Number) row[1]).longValue(), (String) row[2]))
            .toList();
    }

    /**
     * The facet rail beside the results.
     *
     * <p>One query per attribute, because each one's counts must exclude its own
     * selection. Grouping them into a single query would be faster and wrong —
     * every facet would collapse to the value already chosen.
     */
    private List<Facets> facets(SearchQuery query) {
        return facetLabels.assemble(index.facetableAttributes(query),
            code -> index.facetCounts(query.without(code), code).stream()
                .map(c -> new FacetLabels.Count(c.optionCode(), c.count(), c.optionLabel()))
                .toList(),
            query::selected);
    }
}
