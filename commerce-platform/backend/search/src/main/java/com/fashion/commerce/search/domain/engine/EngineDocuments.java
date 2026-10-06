package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fashion.commerce.search.domain.MarketPrice;
import com.fashion.commerce.search.domain.SearchDocument;
import com.fashion.commerce.search.domain.SearchIndexMirror.MirroredDocument;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A {@link SearchDocument} as the cluster stores it.
 *
 * <p>Field for field the same document PostgreSQL holds, plus what a cluster
 * cannot compute at query time the way SQL can:
 *
 * <ul>
 *   <li>{@code marketPrices} — the rows PostgreSQL joins from
 *       {@code search_price_projection}, nested so a price filter and its
 *       market are matched on the same entry;</li>
 *   <li>{@code discountPercent} — computed once, because a percentage off is
 *       arithmetic on two fields and a script per document per query is the
 *       slow way to do it;</li>
 *   <li>{@code categoryLabels} — code and name joined, because PostgreSQL zips
 *       the two arrays by position and an aggregation cannot;</li>
 *   <li>{@code attributeKeys} — which attributes the product has, because there
 *       is no aggregation over field names;</li>
 *   <li>{@code phrases} — the typeahead candidates (name, brand, categories),
 *       nested so a suggestion counts the products behind it.</li>
 * </ul>
 */
final class EngineDocuments {

    /** Separates a code from its label in {@code categoryLabels}; never in either. */
    static final String LABEL_SEPARATOR = "\u001f";

    private EngineDocuments() {}

    /** One document per product per store, so a store's re-publish overwrites in place. */
    static String id(UUID storeId, UUID productId) {
        return storeId + ":" + productId;
    }

    static ObjectNode toJson(ObjectMapper json, MirroredDocument mirrored) {
        SearchDocument d = mirrored.document();
        ObjectNode doc = json.createObjectNode();
        doc.put("productId", d.productId().toString());
        doc.put("storeId", d.storeId().toString());
        doc.put("code", d.code());
        doc.put("name", d.name());
        if (d.brand() != null) doc.put("brand", d.brand());
        if (d.imageUrl() != null) doc.put("imageUrl", d.imageUrl());
        doc.put("searchText", d.searchableText());
        doc.put("fuzzyText", d.fuzzyText());
        strings(doc.putArray("swatches"), d.swatches());
        strings(doc.putArray("sizes"), d.sizes());
        strings(doc.putArray("categories"), d.categoryCodes());
        strings(doc.putArray("collections"), d.collectionCodes());
        zip(doc.putArray("categoryLabels"), d.categoryCodes(), d.categoryNames());
        zip(doc.putArray("collectionLabels"), d.collectionCodes(), d.collectionNames());

        ObjectNode attributes = doc.putObject("attributes");
        ArrayNode keys = doc.putArray("attributeKeys");
        for (Map.Entry<String, List<String>> entry : d.attributes().entrySet()) {
            strings(attributes.putArray(entry.getKey()), entry.getValue());
            keys.add(entry.getKey());
        }

        number(doc, "priceFrom", d.priceFrom());
        number(doc, "priceTo", d.priceTo());
        number(doc, "highestMrp", d.highestMrp());
        number(doc, "discountPercent", discount(d.priceFrom(), d.highestMrp()));
        number(doc, "rating", d.rating());
        doc.put("reviewCount", d.reviewCount());
        doc.put("inStock", d.inStock());
        if (d.productCreatedAt() != null) doc.put("productCreatedAt", d.productCreatedAt().toString());

        ArrayNode prices = doc.putArray("marketPrices");
        for (MarketPrice price : mirrored.marketPrices()) {
            ObjectNode p = prices.addObject();
            p.put("websiteMarketId", price.websiteMarketId().toString());
            if (price.marketId() != null) p.put("marketId", price.marketId().toString());
            p.put("currency", price.currency());
            number(p, "priceFrom", price.priceFrom());
            number(p, "priceTo", price.priceTo());
            number(p, "highestMrp", price.highestMrp());
            number(p, "discountPercent", discount(price.priceFrom(), price.highestMrp()));
        }

        // The same three sources PostgreSQL's typeahead reads, de-duplicated so
        // a product whose name is its category does not count twice.
        Set<String> phrases = new LinkedHashSet<>();
        phrases.add(d.name());
        if (d.brand() != null) phrases.add(d.brand());
        phrases.addAll(d.categoryNames());
        ArrayNode phraseNodes = doc.putArray("phrases");
        phrases.forEach(value -> phraseNodes.addObject().put("value", value));
        return doc;
    }

    /** A {@code _bulk} body: one index action per document. */
    static String bulkIndex(ObjectMapper json, String indexName, List<MirroredDocument> documents) {
        StringBuilder ndjson = new StringBuilder();
        for (MirroredDocument mirrored : documents) {
            SearchDocument d = mirrored.document();
            ObjectNode action = json.createObjectNode();
            action.putObject("index").put("_index", indexName).put("_id", id(d.storeId(), d.productId()));
            ndjson.append(write(json, action)).append('\n')
                  .append(write(json, toJson(json, mirrored))).append('\n');
        }
        return ndjson.toString();
    }

    static String bulkDelete(ObjectMapper json, String indexName, UUID storeId, UUID productId) {
        ObjectNode action = json.createObjectNode();
        action.putObject("delete").put("_index", indexName).put("_id", id(storeId, productId));
        return write(json, action) + "\n";
    }

    /**
     * Percent off, the way PostgreSQL computes it at query time:
     * {@code (mrp - from) * 100 / mrp}, and nothing at all without a positive
     * MRP — a product with no "was" price has no discount, never 100% off.
     */
    static BigDecimal discount(BigDecimal from, BigDecimal mrp) {
        if (from == null || mrp == null || mrp.signum() <= 0) return null;
        return mrp.subtract(from).multiply(BigDecimal.valueOf(100))
            .divide(mrp, 6, RoundingMode.HALF_UP);
    }

    private static void strings(ArrayNode array, List<String> values) {
        if (values != null) values.forEach(array::add);
    }

    private static void zip(ArrayNode array, List<String> codes, List<String> names) {
        if (codes == null || names == null) return;
        for (int i = 0; i < Math.min(codes.size(), names.size()); i++) {
            array.add(codes.get(i) + LABEL_SEPARATOR + names.get(i));
        }
    }

    private static void number(ObjectNode node, String field, BigDecimal value) {
        if (value != null) node.put(field, value);
    }

    private static String write(ObjectMapper json, Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (IOException e) {
            throw new IllegalStateException("Unserialisable search document", e);
        }
    }
}
