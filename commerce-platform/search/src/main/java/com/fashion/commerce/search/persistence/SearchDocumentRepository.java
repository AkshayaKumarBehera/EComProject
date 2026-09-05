package com.fashion.commerce.search.persistence;

import com.fashion.commerce.search.domain.SearchDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;

/** Writes the index. Everything here is a projection — never a source of truth. */
@Repository
public class SearchDocumentRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public SearchDocumentRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * Writes one document.
     *
     * <p>The {@code english} configuration is used for stemming, not for
     * language: it collapses plurals, so a shopper typing "saree" finds things
     * filed under "Sarees" and "kurta" finds "Kurtas". Indian transliterations
     * are not English words and pass through unstemmed, which is what the
     * trigram index is for.
     *
     * <p>{@code to_tsvector} and the fuzzy string are computed here rather than
     * by a trigger, so the analysis rules live in the same place as the document
     * that feeds them — and so an Elasticsearch adapter can drop them entirely
     * rather than inherit a trigger nobody remembers.
     */
    public void upsert(SearchDocument doc) {
        jdbc.update("""
            INSERT INTO search_document (
                product_id, store_id, code, name, brand, image_url, document,
                price_from, price_to, highest_mrp, rating, review_count, in_stock,
                product_created_at, text_search, text_fuzzy, indexed_at)
            VALUES (?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, ?,
                    to_tsvector('english', unaccent(?)), ?, now())
            ON CONFLICT (product_id, store_id) DO UPDATE SET
                code = EXCLUDED.code, name = EXCLUDED.name, brand = EXCLUDED.brand,
                image_url = EXCLUDED.image_url, document = EXCLUDED.document,
                price_from = EXCLUDED.price_from, price_to = EXCLUDED.price_to,
                highest_mrp = EXCLUDED.highest_mrp, rating = EXCLUDED.rating,
                review_count = EXCLUDED.review_count, in_stock = EXCLUDED.in_stock,
                product_created_at = EXCLUDED.product_created_at,
                text_search = EXCLUDED.text_search, text_fuzzy = EXCLUDED.text_fuzzy,
                indexed_at = now()
            """,
            doc.productId(), doc.storeId(), doc.code(), doc.name(), doc.brand(),
            doc.imageUrl(), payload(doc), doc.priceFrom(), doc.priceTo(), doc.highestMrp(),
            doc.rating(), doc.reviewCount(), doc.inStock(),
            java.sql.Timestamp.from(doc.productCreatedAt()),
            doc.searchableText(), doc.fuzzyText());
    }

    public void delete(UUID productId, UUID storeId) {
        jdbc.update("DELETE FROM search_document WHERE product_id = ? AND store_id = ?",
            productId, storeId);
    }

    public void deleteAllFor(UUID productId) {
        jdbc.update("DELETE FROM search_document WHERE product_id = ?", productId);
    }

    // ------------------------------------------------------------ rebuild queue

    public int queueAll(Collection<UUID> productIds) {
        if (productIds.isEmpty()) return 0;
        int[][] written = jdbc.batchUpdate("""
            INSERT INTO search_reindex_queue (product_id) VALUES (?)
            ON CONFLICT (product_id) DO UPDATE SET queued_at = now()
            """, productIds, 500, (ps, id) -> ps.setObject(1, id));
        return Arrays.stream(written).flatMapToInt(Arrays::stream).sum();
    }

    public List<UUID> claimQueued(int batchSize) {
        // SKIP LOCKED so several application instances can rebuild in parallel
        // without processing the same product twice or blocking each other.
        return jdbc.queryForList("""
            DELETE FROM search_reindex_queue
             WHERE product_id IN (
                   SELECT product_id FROM search_reindex_queue
                    ORDER BY queued_at FOR UPDATE SKIP LOCKED LIMIT ?)
            RETURNING product_id
            """, UUID.class, batchSize);
    }

    public long queueDepth() {
        Long n = jdbc.queryForObject("SELECT count(*) FROM search_reindex_queue", Long.class);
        return n == null ? 0 : n;
    }

    private String payload(SearchDocument doc) {
        // A mutable map rather than Map.of(): that factory tops out at ten
        // key-value pairs, and this document already needs more than that once
        // sizes and collections join the swatches/categories/attributes it
        // started with.
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("code", doc.code());
        fields.put("name", doc.name());
        fields.put("brand", doc.brand() == null ? "" : doc.brand());
        fields.put("swatches", doc.swatches());
        fields.put("sizes", doc.sizes());
        fields.put("categories", doc.categoryCodes());
        fields.put("categoryNames", doc.categoryNames());
        fields.put("collections", doc.collectionCodes());
        fields.put("collectionNames", doc.collectionNames());
        // Nested exactly as an Elasticsearch object field would be, so a
        // filter written against one works against the other.
        fields.put("attributes", doc.attributes());
        fields.put("summary", doc.summary() == null ? "" : doc.summary());
        fields.put("description", doc.description() == null ? "" : doc.description());
        try {
            return json.writeValueAsString(fields);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Search document is not serialisable", e);
        }
    }
}
