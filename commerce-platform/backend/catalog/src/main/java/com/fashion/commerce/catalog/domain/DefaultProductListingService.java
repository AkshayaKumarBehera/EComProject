package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.catalog.persistence.CatalogListingRepository;
import com.fashion.commerce.catalog.persistence.CatalogListingRepository.ListingRow;
import com.fashion.commerce.catalog.persistence.AttributeLabelRepository;
import com.fashion.commerce.catalog.persistence.CategoryRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultProductListingService implements ProductListingService {

    private static final String FALLBACK_LOCALE = "en-IN";
    private static final int MAX_PAGE_SIZE = 96;
    private static final String LEGACY_CURRENCY = "INR";

    /**
     * Sort options, as an allow-list mapped to SQL.
     *
     * <p>An allow-list rather than passing the parameter through: the sort clause
     * is interpolated into the query because PostgreSQL cannot bind an ORDER BY,
     * so anything reaching it must come from this map and never from a request.
     */
    private static final Map<String, String> SORTS = Map.of(
        "newest",     "s.created_at DESC, s.id",
        "name",       "name ASC, s.id",
        "price_asc",  "priced.price_from ASC, s.id",
        "price_desc", "priced.price_from DESC, s.id");

    private final CatalogListingRepository listings;
    private final CategoryRepository categories;
    private final AttributeLabelRepository labels;
    private final MediaUrls urls;

    DefaultProductListingService(CatalogListingRepository listings, CategoryRepository categories, AttributeLabelRepository labels, MediaUrls urls) {
        this.listings = listings;
        this.categories = categories;
        this.labels = labels;
        this.urls = urls;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPage inCategory(String categoryCode, UUID storeId, String locale,
                                  ProductFilter filter, String sort, int page, int size) {
        return inCategoryForMarket(categoryCode, storeId, null, locale, filter, sort, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPage inCategoryForMarket(String categoryCode, UUID storeId, UUID marketId,
                                           String locale, ProductFilter filter, String sort,
                                           int page, int size) {
        return inCategoryForMarket(categoryCode, storeId, marketId, LEGACY_CURRENCY, locale,
            filter, sort, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPage inCategoryForMarket(String categoryCode, UUID storeId, UUID marketId,
                                           String currency, String locale, ProductFilter filter,
                                           String sort, int page, int size) {
        var category = categories.findByCode(categoryCode)
            .orElseThrow(() -> BusinessException.notFound("Category", categoryCode));

        String resolvedSort = SORTS.containsKey(sort) ? sort : "newest";
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        // Descendants, because "Women" means everything beneath it.
        Set<UUID> scope = categories.findDescendantIds(category.getId());

        // Both calls apply the same sellable definition — visible, active and
        // publicly priced — so the total always describes the rows that follow.
        long total = listings.countInCategories(scope, storeId, marketId, currency, filter);

        List<ListingRow> rows = listings.listInCategories(scope, storeId, marketId, currency, filter,
            locale == null ? FALLBACK_LOCALE : locale, FALLBACK_LOCALE,
            SORTS.get(resolvedSort), safeSize, safePage * safeSize);

        Map<UUID, List<String>> swatches =
            listings.swatches(rows.stream().map(ListingRow::id).toList());

        List<ProductListItem> items = rows.stream()
            .map(row -> toItem(row, swatches.getOrDefault(row.id(), List.of())))
            .toList();

        return new ProductPage(items, facets(scope, storeId, marketId, currency, filter, locale),
            safePage, safeSize, total, resolvedSort);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPage byCodes(List<String> codes, UUID storeId, UUID marketId,
                               String currency, String locale) {
        if (codes == null || codes.isEmpty()) {
            return new ProductPage(List.of(), List.of(), 0, 0, 0, "relevance");
        }
        // Bounded, so a tampered-with browser store cannot walk the catalogue
        // one request at a time.
        List<String> requested = codes.stream().filter(c -> c != null && !c.isBlank())
            .distinct().limit(MAX_PAGE_SIZE).toList();

        List<ListingRow> rows = listings.listByCodes(requested, storeId, marketId,
            currency == null ? LEGACY_CURRENCY : currency,
            locale == null ? FALLBACK_LOCALE : locale, FALLBACK_LOCALE);

        Map<UUID, List<String>> swatches =
            listings.swatches(rows.stream().map(ListingRow::id).toList());

        List<ProductListItem> items = rows.stream()
            .map(row -> toItem(row, swatches.getOrDefault(row.id(), List.of())))
            .toList();

        return new ProductPage(items, List.of(), 0, items.size(), items.size(), "relevance");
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
     * The facet rail beside the grid.
     *
     * <p>Only attributes that some product in this category actually carries are
     * offered — a "Sleeve" filter on a handbag listing is noise, and one that
     * every product shares filters nothing.
     */
    private List<Facet> facets(Set<UUID> scope, UUID storeId, UUID marketId, String currency,
                               ProductFilter filter, String locale) {
        Map<String, String> attributeLabels = labels.attributeLabels(locale);
        Map<String, String> optionLabels = labels.optionLabels(locale);
        String resolvedLocale = locale == null ? FALLBACK_LOCALE : locale;

        return listings.facetableAttributesIn(scope, storeId).stream()
            .map(code -> {
                Set<String> selected = filter.selected(code);
                List<Facet.Value> values =
                    listings.facetCounts(scope, storeId, marketId, currency, filter, code,
                            resolvedLocale, FALLBACK_LOCALE).stream()
                        .map(c -> new Facet.Value(c.optionCode(),
                            // A zipped facet (category, collection) already
                            // carries its own label; everything else falls
                            // back to the translation table, then the raw code.
                            c.optionLabel() != null ? c.optionLabel()
                                : optionLabels.getOrDefault(code + "/" + c.optionCode(), c.optionCode()),
                            c.count(), selected.contains(c.optionCode())))
                        .toList();
                String name = VIRTUAL_FACET_LABELS.getOrDefault(code,
                    attributeLabels.getOrDefault(code, code));
                return new Facet(code, name, values);
            })
            // A single-valued facet cannot narrow anything: every product in the
            // list already matches it, so ticking it changes nothing.
            .filter(facet -> facet.values().size() > 1)
            .toList();
    }

    private ProductListItem toItem(ListingRow row, List<String> swatches) {
        return new ProductListItem(row.id(), row.code(), row.name(), row.brandName(),
            urls.urlFor(row.imageKey()), swatches, row.priceFrom(), row.priceTo(), row.highestMrp(),
            row.priceFrom().compareTo(row.priceTo()) != 0,
            row.rating(), row.reviewCount());
    }
}
