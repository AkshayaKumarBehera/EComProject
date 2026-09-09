package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccSearchQueryCodec;
import com.fashion.commerce.search.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * OCC-compatible product search.
 *
 * <p>An adapter, not a second search implementation: it translates the OCC
 * request and response shapes onto {@link ProductSearchService} and adds
 * nothing of its own. That is the reason the port exists — an existing SAP
 * storefront can be pointed at this platform during a strangler migration
 * without either side being rewritten, and the day it is retired this class is
 * deleted and nothing beneath it moves.
 *
 * <p>Mounted under {@code /occ/v2} to match SAP's own base path, and
 * deliberately not at the bare {@code /{baseSiteId}} the specification implies:
 * a single-segment wildcard at the root would match {@code /account},
 * {@code /auth} and every other route in the application.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/products")
class OccProductSearchController {

    /** OCC sort codes mapped onto the port's. Unknown codes fall back. */
    private static final Map<String, String> SORTS = Map.of(
        "relevance", "relevance",
        "topRated", "rating",
        "price-asc", "price_asc",
        "price-desc", "price_desc",
        "name-asc", "name",
        "newest", "newest");

    /** What a client renders in the sort dropdown, in OCC's own vocabulary. */
    private static final List<Map.Entry<String, String>> SORT_LABELS = List.of(
        Map.entry("relevance", "Relevance"),
        Map.entry("topRated", "Top Rated"),
        Map.entry("price-asc", "Price (lowest first)"),
        Map.entry("price-desc", "Price (highest first)"),
        Map.entry("name-asc", "Name (A-Z)"),
        Map.entry("newest", "Newest"));

    /** How many values a client shows before its "show more" control. */
    private static final int TOP_VALUES = 5;

    /** OOTB orders the facet rail by priority; one index gives no basis to rank. */
    private static final Integer FACET_PRIORITY = 0;

    private final ProductSearchService search;
    private final StoreDirectory stores;

    OccProductSearchController(ProductSearchService search, StoreDirectory stores) {
        this.search = search;
        this.stores = stores;
    }

    @GetMapping("/search")
    OccDtos.ProductSearchPage search(@PathVariable String baseSiteId,
                                     @RequestParam(required = false) String query,
                                     @RequestParam(required = false) String sort,
                                     @RequestParam(defaultValue = "0") int currentPage,
                                     @RequestParam(defaultValue = "20") int pageSize,
                                     @RequestParam(defaultValue = "DEFAULT") String fields,
                                     @RequestParam(required = false) String searchQueryContext) {

        // The base site is the store. An unknown one is a 404 rather than an
        // empty result: a client pointed at the wrong site should hear about it.
        UUID storeId = stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));

        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse(query);
        // The explicit sort parameter wins over the one embedded in the query,
        // because that is the one the user just clicked.
        String effectiveSort = sort != null && !sort.isBlank() ? sort : parsed.sort();
        parsed = parsed.withSort(effectiveSort);

        SearchResult result = search.search(new SearchQuery(storeId,
            parsed.freeText().isBlank() ? null : parsed.freeText(),
            null, parsed.asFilters(), null, null, null, null,
            SORTS.get(effectiveSort), currentPage, pageSize));

        // searchQueryContext selects between Solr configurations in OOTB — a
        // different index for typeahead than for a results page. This platform
        // has one index, so the parameter is accepted and has no effect. It is
        // taken rather than rejected because an OOTB client sends it routinely
        // and a 400 would be a worse answer than an identical result.
        return page(result, parsed, baseSiteId, fields);
    }

    // ------------------------------------------------------------ translation

    private OccDtos.ProductSearchPage page(SearchResult result, OccSearchQueryCodec parsed,
                                           String baseSiteId, String fields) {
        String current = parsed.serialize();

        return new OccDtos.ProductSearchPage(
            parsed.freeText(),
            categoryCode(parsed),
            null,   // keyword redirects are a merchandising feature, not built
            result.didYouMean() == null ? null
                : new OccDtos.SpellingSuggestion(result.didYouMean(),
                    new OccSearchQueryCodec(result.didYouMean(), parsed.sort(), List.of())
                        .serialize()),
            result.hits().stream().map(hit -> product(hit, fields)).toList(),
            sorts(parsed.sort()),
            new OccDtos.Pagination(result.page(), result.size(), result.totalPages(),
                result.totalHits(), parsed.sort()),
            queryRef(current, baseSiteId),
            breadcrumbs(result, parsed, baseSiteId),
            result.facets().stream().map(f -> facet(f, parsed, baseSiteId)).toList());
    }

    /**
     * {@code fields} controls verbosity, as OCC clients expect.
     *
     * <p>BASIC is what a typeahead list needs; DEFAULT is a results grid. It is
     * honoured rather than ignored because a client asking for BASIC over a slow
     * connection is asking for a smaller payload, and silently sending
     * everything defeats the only reason the parameter exists.
     */
    private OccDtos.Product product(SearchHit hit, String fields) {
        boolean basic = "BASIC".equalsIgnoreCase(fields);

        OccDtos.Price price = price(hit.priceFrom(), hit.priceVaries() ? "FROM" : "BUY");

        // A range only when the SKUs genuinely differ; emitting one that collapses
        // to a single value makes every tile render "from ₹X" for no reason.
        OccDtos.PriceRange range = hit.priceVaries()
            ? new OccDtos.PriceRange(price(hit.priceFrom(), "BUY"), price(hit.priceTo(), "BUY"))
            : null;

        List<OccDtos.Image> images = hit.imageUrl() == null ? List.of()
            : List.of(new OccDtos.Image("PRIMARY", "product", hit.imageUrl(), hit.name(), 0));

        return new OccDtos.Product(hit.code(), hit.name(), "/p/" + hit.code(),
            null, null, hit.brand(),
            hit.inStock(), Boolean.FALSE,
            basic || hit.rating() == null ? null : hit.rating().doubleValue(),
            basic ? null : hit.reviewCount(),
            price, basic ? null : range,
            basic ? List.of() : images,
            basic ? null : stock(hit),
            Boolean.FALSE, Boolean.FALSE, null, Boolean.FALSE);
    }

    private OccDtos.Price price(java.math.BigDecimal amount, String type) {
        return amount == null ? null
            : new OccDtos.Price("INR", amount, type,
                com.fashion.commerce.occ.OccProductMapper.formatted(amount), 1L, null);
    }

    /**
     * Stock as OOTB expresses it.
     *
     * <p>The index holds only whether any SKU of the style is buyable, so the
     * level is not published — a number invented here would be wrong the moment
     * a size sold out, and clients that show "only 2 left" would show it falsely.
     * The status alone is honest and is what OOTB clients branch on.
     */
    private OccDtos.Stock stock(SearchHit hit) {
        return new OccDtos.Stock(hit.inStock() ? "inStock" : "outOfStock", null, Boolean.FALSE);
    }

    /**
     * A facet, with the query string a client follows for each value.
     *
     * <p>The client never composes these itself — it follows what the server
     * returns, which is exactly what lets the facet vocabulary change without a
     * storefront release.
     */
    private OccDtos.Facet facet(Facets source, OccSearchQueryCodec parsed, String baseSiteId) {
        List<OccDtos.FacetValue> values = source.values().stream()
            .map(v -> new OccDtos.FacetValue(v.label(), v.count(),
                queryRef(parsed.toggled(source.code(), v.code()), baseSiteId), v.selected()))
            .toList();

        // topValues is what a client shows above its "show more" control, so it
        // is a genuine sublist — a count there would leave that section empty.
        // Anything already selected belongs in it whatever its rank, or ticking
        // a value from the long tail makes it vanish behind the fold.
        List<OccDtos.FacetValue> top = values.stream()
            .filter(v -> Boolean.TRUE.equals(v.selected())).collect(
                java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        values.stream().filter(v -> !top.contains(v)).limit(Math.max(0, TOP_VALUES - top.size()))
            .forEach(top::add);

        return new OccDtos.Facet(source.code(), FACET_PRIORITY, Boolean.FALSE,
            Boolean.TRUE, Boolean.TRUE, top, values);
    }

    /** The category this search is scoped to, if a facet named one. */
    private String categoryCode(OccSearchQueryCodec parsed) {
        return parsed.facets().stream()
            .filter(f -> "category".equals(f.getKey()) || "allCategories".equals(f.getKey()))
            .map(java.util.Map.Entry::getValue).findFirst().orElse(null);
    }

    /** One chip per active selection, each carrying the query that removes it. */
    private List<OccDtos.Breadcrumb> breadcrumbs(SearchResult result, OccSearchQueryCodec parsed,
                                                 String baseSiteId) {
        Map<String, Facets> byCode = new LinkedHashMap<>();
        result.facets().forEach(f -> byCode.put(f.code(), f));

        return parsed.facets().stream().map(selection -> {
            Facets facet = byCode.get(selection.getKey());
            String facetName = facet == null ? selection.getKey() : facet.name();
            String valueName = facet == null ? selection.getValue()
                : facet.values().stream()
                    .filter(v -> v.code().equals(selection.getValue()))
                    .map(Facets.Value::label).findFirst().orElse(selection.getValue());

            return new OccDtos.Breadcrumb(selection.getKey(), facetName,
                selection.getValue(), valueName,
                queryRef(parsed.without(selection.getKey(), selection.getValue()), baseSiteId),
                // truncateQuery drops this selection and everything applied
                // after it — for clients that render the chips as a path rather
                // than as independent tags.
                queryRef(parsed.truncatedAt(selection.getKey(), selection.getValue()),
                    baseSiteId));
        }).toList();
    }

    private List<OccDtos.Sort> sorts(String selected) {
        return SORT_LABELS.stream()
            .map(e -> new OccDtos.Sort(e.getKey(), e.getValue(), e.getKey().equals(selected)))
            .toList();
    }

    private OccDtos.SearchState queryRef(String value, String baseSiteId) {
        return new OccDtos.SearchState(new OccDtos.Query(value),
            "/occ/v2/" + baseSiteId + "/products/search?query=" + value);
    }
}
