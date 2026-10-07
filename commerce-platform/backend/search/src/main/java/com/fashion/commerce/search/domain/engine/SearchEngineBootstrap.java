package com.fashion.commerce.search.domain.engine;

import com.fashion.commerce.search.api.SearchIndexService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Creates the cluster index and fills it.
 *
 * <p>A new cluster index is empty, and the catalogue's seed and migrated data
 * emit no events — so creating it always queues the whole catalogue, the same
 * full rebuild the Backoffice offers. Tried at startup and then on a schedule:
 * a cluster that is down when the application starts must not stop the shop
 * from starting, and must still get its index once it is back.
 */
public class SearchEngineBootstrap {

    private static final Logger log = LoggerFactory.getLogger(SearchEngineBootstrap.class);

    private final EngineIndexMirror mirror;
    private final SearchIndexService index;

    SearchEngineBootstrap(EngineIndexMirror mirror, SearchIndexService index) {
        this.mirror = mirror;
        this.index = index;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() { ensure(); }

    @Scheduled(fixedDelayString = "${commerce.search.cluster.bootstrap-interval:60000}",
               initialDelayString = "${commerce.search.cluster.bootstrap-interval:60000}")
    public void ensure() {
        try {
            mirror.ensureIndex();
            if (mirror.takeRebuildNeeded()) {
                int queued = index.reindexAll();
                log.info("Created search index; queued {} products to fill it", queued);
            }
        } catch (RuntimeException e) {
            // Logged by type only: the cause can carry a response body.
            log.warn("Search engine not ready yet ({}); will retry", e.getClass().getSimpleName());
        }
    }
}
