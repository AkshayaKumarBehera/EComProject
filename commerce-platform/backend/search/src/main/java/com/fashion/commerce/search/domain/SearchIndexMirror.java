package com.fashion.commerce.search.domain;

import java.util.List;
import java.util.UUID;

/**
 * Where search documents go besides PostgreSQL.
 *
 * <p>PostgreSQL always holds the documents — they are the projection the
 * index is rebuilt from, and what search falls back to when the engine is
 * switched back. When {@code commerce.search.engine} selects a cluster, every
 * write and removal is mirrored to it in the same indexing pass.
 *
 * <p>A mirror write that fails throws. The pass runs inside the rebuild
 * transaction, so the products stay queued and are retried — a cluster that
 * silently missed a write would serve a product that was withdrawn, or never
 * serve one that was published.
 */
public interface SearchIndexMirror {

    record MirroredDocument(SearchDocument document, List<MarketPrice> marketPrices) {}

    void write(List<MirroredDocument> documents);

    void delete(UUID productId, UUID storeId);

    /** Removes the product from every store. */
    void deleteAll(UUID productId);

    /** PostgreSQL only: nothing to mirror to. */
    SearchIndexMirror NONE = new SearchIndexMirror() {
        @Override public void write(List<MirroredDocument> documents) { }
        @Override public void delete(UUID productId, UUID storeId) { }
        @Override public void deleteAll(UUID productId) { }
    };
}
