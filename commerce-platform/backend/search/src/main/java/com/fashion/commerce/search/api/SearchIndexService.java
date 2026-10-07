package com.fashion.commerce.search.api;

import java.util.UUID;

/**
 * Keeps the index true.
 *
 * <p>Fed by the transactional outbox rather than by dual-writing: writing to the
 * database and the index in the same breath produces silent divergence that
 * nobody notices until a merchandiser swears a product is live and search cannot
 * find it.
 */
public interface SearchIndexService {

    /** Rebuilds one product's documents across every store that publishes it. */
    void reindex(UUID productId);

    /** Removes a product from one store's index. */
    void remove(UUID productId, UUID storeId);

    /**
     * Queues the whole catalogue for rebuilding.
     *
     * <p>The bootstrap path, and the one an engine swap uses. Seed and migrated
     * data is written by SQL that bypasses the services and so emits no events,
     * which means outbox replay is not a backfill mechanism.
     *
     * @return how many products were queued
     */
    int reindexAll();

    /** Drains the rebuild queue. Returns how many documents were written. */
    int drainQueue(int batchSize);

    /**
     * Queues every product of each store whose market configuration changed
     * since its documents were last built — websites, markets, their default
     * countries or enabled currencies, which decide the per-market prices a
     * document carries. None of those changes is a product event, so without
     * this a newly activated market stays unpriced in the index until somebody
     * remembers to rebuild it.
     *
     * @return how many stores were queued
     */
    int requeueStoresWithChangedContext();
}
