package com.fashion.commerce.search.domain;

import com.fashion.commerce.catalog.api.MediaUrls;
import com.fashion.commerce.catalog.api.ProductIndexProjection;
import com.fashion.commerce.catalog.api.ProductIndexService;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.search.persistence.SearchDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultSearchIndexService implements SearchIndexService {

    private static final Logger log = LoggerFactory.getLogger(DefaultSearchIndexService.class);

    private final ProductIndexService catalogue;
    private final InventoryService inventory;
    private final MediaUrls mediaUrls;
    private final SearchDocumentRepository documents;

    DefaultSearchIndexService(ProductIndexService catalogue, InventoryService inventory,
                              MediaUrls mediaUrls, SearchDocumentRepository documents) {
        this.catalogue = catalogue;
        this.inventory = inventory;
        this.mediaUrls = mediaUrls;
        this.documents = documents;
    }

    @Override
    @Transactional
    public void reindex(UUID productId) {
        List<UUID> stores = catalogue.storesPublishing(productId);
        if (stores.isEmpty()) {
            // Unpublished everywhere, or never published. Either way it must not
            // be findable, and leaving a stale document is how a withdrawn
            // product keeps turning up in results.
            documents.deleteAllFor(productId);
            return;
        }
        for (UUID storeId : stores) indexBatch(List.of(productId), storeId);
    }

    @Override
    @Transactional
    public void remove(UUID productId, UUID storeId) {
        documents.delete(productId, storeId);
    }

    @Override
    @Transactional
    public int reindexAll() {
        List<UUID> all = catalogue.allProductIds();
        documents.queueAll(all);
        log.info("Queued {} products for reindexing", all.size());
        return all.size();
    }

    @Override
    @Transactional
    public int drainQueue(int batchSize) {
        List<UUID> claimed = documents.claimQueued(batchSize);
        if (claimed.isEmpty()) return 0;

        // Grouped by store rather than per product: the projection is a batched
        // query per store, and calling it once per product is the whole thing
        // this design exists to avoid.
        Map<UUID, List<UUID>> byStore = new LinkedHashMap<>();
        for (UUID productId : claimed) {
            List<UUID> stores = catalogue.storesPublishing(productId);
            if (stores.isEmpty()) { documents.deleteAllFor(productId); continue; }
            for (UUID storeId : stores) {
                byStore.computeIfAbsent(storeId, k -> new ArrayList<>()).add(productId);
            }
        }
        int written = 0;
        for (var entry : byStore.entrySet()) {
            written += indexBatch(entry.getValue(), entry.getKey());
        }
        return written;
    }

    // ----------------------------------------------------------------- detail

    private int indexBatch(List<UUID> productIds, UUID storeId) {
        List<ProductIndexProjection> projections = catalogue.project(productIds, storeId);

        // Anything the projection dropped has no public price, so it cannot be
        // bought and must not be findable. Removing rather than skipping matters:
        // a product whose price was withdrawn has a document already.
        Set<UUID> priced = new HashSet<>();
        projections.forEach(p -> priced.add(p.productId()));
        productIds.stream().filter(id -> !priced.contains(id))
            .forEach(id -> documents.delete(id, storeId));

        if (projections.isEmpty()) return 0;

        List<UUID> variantIds = projections.stream()
            .flatMap(p -> p.variantIds().stream()).toList();
        Map<UUID, Integer> available = inventory.availableInStore(variantIds, storeId);

        for (ProductIndexProjection projection : projections) {
            // In stock means any SKU of the style can be bought — which is what
            // "in stock" means on a listing tile, where no size has been chosen.
            boolean inStock = projection.variantIds().stream()
                .anyMatch(v -> available.getOrDefault(v, 0) > 0);

            documents.upsert(SearchDocument.from(projection, storeId,
                mediaUrls.urlFor(projection.imageKey()), inStock));
        }
        return projections.size();
    }
}
