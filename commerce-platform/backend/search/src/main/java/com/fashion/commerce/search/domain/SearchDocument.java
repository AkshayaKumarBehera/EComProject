package com.fashion.commerce.search.domain;

import com.fashion.commerce.catalog.api.ProductIndexProjection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * One product as the index holds it.
 *
 * <p>Shaped as an Elasticsearch document rather than as a PostgreSQL row,
 * because this shape is the part that has to survive the engine change. The
 * table stores it as JSONB with a handful of columns promoted alongside for
 * filtering and sorting; an Elasticsearch adapter maps the same object onto a
 * mapping and changes nothing else.
 */
public record SearchDocument(UUID productId, UUID storeId, String code, String name,
                             String summary, String description, String brand,
                             String imageUrl, List<String> swatches, List<String> sizes,
                             List<String> categoryCodes, List<String> categoryNames,
                             List<String> collectionCodes, List<String> collectionNames,
                             Map<String, List<String>> attributes,
                             BigDecimal priceFrom, BigDecimal priceTo, BigDecimal highestMrp,
                             BigDecimal rating, int reviewCount, boolean inStock,
                             Instant productCreatedAt) {

    public static SearchDocument from(ProductIndexProjection p, UUID storeId,
                                      String imageUrl, boolean inStock) {
        return new SearchDocument(p.productId(), storeId, p.code(), p.name(), p.summary(),
            p.description(), p.brand(), imageUrl, p.swatches(), p.sizes(), p.categoryCodes(),
            p.categoryNames(), p.collectionCodes(), p.collectionNames(), p.attributes(),
            p.priceFrom(), p.priceTo(), p.highestMrp(),
            p.rating(), p.reviewCount(), inStock, p.createdAt());
    }

    /**
     * The text a query is matched against.
     *
     * <p>Category and brand names are folded in deliberately: a shopper who types
     * "aranya kurta" is combining a brand with a category, and neither word is in
     * the product's own name. Attribute values join too, so "cotton festive" finds
     * things nobody titled that way.
     *
     * <p>The description is left out. It is long enough to dominate term
     * frequency and turn every result into a near-match on nothing in particular.
     */
    public String searchableText() {
        List<String> parts = new ArrayList<>();
        parts.add(name);
        if (brand != null) parts.add(brand);
        if (summary != null) parts.add(summary);
        parts.addAll(categoryNames);
        parts.addAll(collectionNames);
        parts.addAll(swatches);
        attributes.values().forEach(parts::addAll);
        return String.join(" ", parts).replace('-', ' ');
    }

    /**
     * The string trigram similarity runs against.
     *
     * <p>Shorter than the full text on purpose: trigram distance over a long
     * string dilutes to noise, so only the name and brand — the words people
     * actually mistype — are offered to it.
     */
    public String fuzzyText() {
        return (brand == null ? name : name + " " + brand).toLowerCase(Locale.ROOT);
    }

    public boolean priceVaries() {
        return priceFrom != null && priceTo != null && priceFrom.compareTo(priceTo) != 0;
    }
}
