package com.fashion.commerce.search.domain;

import com.fashion.commerce.search.api.SearchIndexService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drains the rebuild queue in the background.
 *
 * <p>Separate from the outbox because a full rebuild is a different shape of
 * work: tens of thousands of documents that must not compete with the handful of
 * live changes the outbox carries. Putting a whole-catalogue reindex through the
 * outbox would bury every order notification behind it.
 */
@Component
class SearchReindexScheduler {

    private static final Logger log = LoggerFactory.getLogger(SearchReindexScheduler.class);
    private static final int BATCH = 200;

    private final SearchIndexService index;

    SearchReindexScheduler(SearchIndexService index) { this.index = index; }

    /**
     * Rebuilds a store when its markets change. Less often than the drain: the
     * check reads every store's configuration, and a market is activated far
     * less often than a product changes.
     */
    @Scheduled(fixedDelayString = "${commerce.search.context-check-interval:30000}",
               initialDelayString = "${commerce.search.context-check-initial-delay:15000}")
    public void checkStoreContexts() {
        try {
            index.requeueStoresWithChangedContext();
        } catch (RuntimeException e) {
            log.error("Search store-context check failed", e);
        }
    }

    // initialDelay as well as fixedDelay: without it the first pass runs the
    // instant the context is ready, before the application is warm — and in
    // tests, before the class that owns the data has finished with it.
    @Scheduled(fixedDelayString = "${commerce.search.reindex-interval:5000}",
               initialDelayString = "${commerce.search.reindex-initial-delay:10000}")
    public void drain() {
        try {
            int written = index.drainQueue(BATCH);
            if (written > 0) log.info("Reindexed {} search documents", written);
        } catch (RuntimeException e) {
            // A scheduled method that throws can be silently unscheduled, so this
            // must survive a transient failure rather than stop rebuilding.
            log.error("Search reindex pass failed", e);
        }
    }
}
