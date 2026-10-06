package com.fashion.commerce.search.domain;

import com.fashion.commerce.catalog.api.MediaUrls;
import com.fashion.commerce.catalog.api.ProductIndexProjection;
import com.fashion.commerce.catalog.api.ProductIndexService;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.search.persistence.SearchDocumentRepository;
import com.fashion.commerce.search.persistence.SearchPriceProjectionRepository;
import com.fashion.commerce.pricing.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

@Service
class DefaultSearchIndexService implements SearchIndexService {

    private static final Logger log = LoggerFactory.getLogger(DefaultSearchIndexService.class);

    private final ProductIndexService catalogue;
    private final InventoryService inventory;
    private final MediaUrls mediaUrls;
    private final SearchDocumentRepository documents;
    private final SearchPriceProjectionRepository priceProjections;
    private final BulkPricingService pricing;
    private final JdbcTemplate jdbc;
    private final SearchIndexMirror mirror;

    DefaultSearchIndexService(ProductIndexService catalogue, InventoryService inventory,
                              MediaUrls mediaUrls, SearchDocumentRepository documents,
                              SearchPriceProjectionRepository priceProjections,
                              BulkPricingService pricing, JdbcTemplate jdbc,
                              SearchIndexMirror mirror) {
        this.mirror = mirror;
        this.catalogue = catalogue;
        this.inventory = inventory;
        this.mediaUrls = mediaUrls;
        this.documents = documents;
        this.priceProjections = priceProjections;
        this.pricing = pricing;
        this.jdbc = jdbc;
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
            priceProjections.deleteAllFor(productId);
            mirror.deleteAll(productId);
            return;
        }
        for (UUID storeId : stores) indexBatch(List.of(productId), storeId);
    }

    @Override
    @Transactional
    public void remove(UUID productId, UUID storeId) {
        documents.delete(productId, storeId);
        priceProjections.delete(productId, storeId);
        mirror.delete(productId, storeId);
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
            if (stores.isEmpty()) {
                documents.deleteAllFor(productId);
                priceProjections.deleteAllFor(productId);
                mirror.deleteAll(productId);
                continue;
            }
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

    @Override
    @Transactional
    public int requeueStoresWithChangedContext() {
        // Everything the per-market price projection below is computed from,
        // in a stable order, so an unchanged configuration hashes identically.
        Map<UUID, String> current = new LinkedHashMap<>();
        jdbc.query("""
            SELECT s.id,
                   md5(COALESCE(string_agg(concat_ws('|', w.id, w.status, w.channel_id,
                                                     wm.id, wm.status, wm.market_id, m.country,
                                                     mc.country_code, wmc.currency, wmc.enabled),
                                           ',' ORDER BY w.id, wm.id, wmc.currency), '')) AS fp
              FROM store s
              LEFT JOIN website w ON w.store_id = s.id
              LEFT JOIN website_market wm ON wm.website_id = w.id
              LEFT JOIN market m ON m.id = wm.market_id
              LEFT JOIN market_country mc ON mc.market_id = m.id AND mc.is_default
              LEFT JOIN website_market_currency wmc ON wmc.website_market_id = wm.id
             GROUP BY s.id
            """, rs -> { current.put(rs.getObject(1, UUID.class), rs.getString(2)); });

        Map<UUID, String> recorded = new java.util.HashMap<>();
        jdbc.query("SELECT store_id, fingerprint FROM search_store_context",
            rs -> { recorded.put(rs.getObject(1, UUID.class), rs.getString(2)); });

        int stores = 0;
        for (var entry : current.entrySet()) {
            if (entry.getValue().equals(recorded.get(entry.getKey()))) continue;
            List<UUID> products = catalogue.publishedIn(entry.getKey());
            documents.queueAll(products);
            jdbc.update("""
                INSERT INTO search_store_context (store_id, fingerprint) VALUES (?, ?)
                ON CONFLICT (store_id) DO UPDATE
                   SET fingerprint = EXCLUDED.fingerprint, checked_at = now()
                """, entry.getKey(), entry.getValue());
            log.info("Store {} market configuration changed; queued {} products for reindexing",
                entry.getKey(), products.size());
            stores++;
        }
        return stores;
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
            .forEach(id -> {
                documents.delete(id, storeId);
                priceProjections.delete(id, storeId);
                mirror.delete(id, storeId);
            });

        if (projections.isEmpty()) return 0;

        List<UUID> variantIds = projections.stream()
            .flatMap(p -> p.variantIds().stream()).toList();
        Map<UUID, Integer> available = inventory.availableInStore(variantIds, storeId);

        List<SearchIndexMirror.MirroredDocument> mirrored = new ArrayList<>(projections.size());
        for (ProductIndexProjection projection : projections) {
            // In stock means any SKU of the style can be bought — which is what
            // "in stock" means on a listing tile, where no size has been chosen.
            boolean inStock = projection.variantIds().stream()
                .anyMatch(v -> available.getOrDefault(v, 0) > 0);

            SearchDocument document = SearchDocument.from(projection, storeId,
                mediaUrls.urlFor(projection.imageKey()), inStock);
            documents.upsert(document);
            mirrored.add(new SearchIndexMirror.MirroredDocument(document,
                projectContextualPrices(projection, storeId)));
        }
        // One bulk write for the batch, after the PostgreSQL rows: if the
        // cluster refuses it, the whole pass rolls back and stays queued.
        mirror.write(mirrored);
        return projections.size();
    }

    private record PriceContext(UUID websiteId, UUID websiteMarketId, UUID marketId,
                                UUID channelId, String country, String currency) {}

    /**
     * Builds only shared B2C discovery projections. Organization/contract
     * dimensions are deliberately absent and are overlaid with BulkPricing
     * after candidate discovery.
     */
    private List<MarketPrice> projectContextualPrices(ProductIndexProjection product, UUID storeId) {
        List<PriceContext> contexts = jdbc.query("""
            SELECT wm.website_id, wm.id, wm.market_id, w.channel_id,
                   COALESCE(mc.country_code, m.country), wmc.currency
              FROM website_market wm
              JOIN website w ON w.id = wm.website_id
              JOIN market m ON m.id = wm.market_id
              JOIN website_market_currency wmc ON wmc.website_market_id = wm.id AND wmc.enabled
              LEFT JOIN market_country mc ON mc.market_id = m.id AND mc.is_default
             WHERE w.store_id = ? AND w.status = 'ACTIVE' AND wm.status = 'ACTIVE'
            """, (rs, n) -> new PriceContext(
                rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getObject(3, UUID.class), rs.getObject(4, UUID.class),
                rs.getString(5), rs.getString(6)), storeId);

        List<MarketPrice> marketPrices = new ArrayList<>();
        for (PriceContext context : contexts) {
            // Anonymous by construction. A shared projection that carried an
            // organization's rules would serve one customer's negotiated prices
            // to every shopper who searched; personalized pricing is overlaid
            // after candidate discovery, never baked into the index.
            PricingContext pricingContext = new PricingContext(storeId, context.websiteId(),
                context.websiteMarketId(), context.marketId(), context.country(), context.currency(),
                context.channelId(), null, CustomerPriceType.B2C, Set.of(), null, Set.of(), null,
                java.time.Instant.now(), false);
            List<PriceRequest> requests = product.variantIds().stream()
                .map(variantId -> PriceRequest.sku(variantId, product.productId(), java.math.BigDecimal.ONE))
                .toList();
            Map<UUID, ContextualPrice> resolved = pricing.resolvePrices(pricingContext, requests);
            priceProjections.replace(product.productId(), storeId, context.websiteMarketId(),
                context.marketId(), context.currency(), resolved.values());
            MarketPrice.of(context.websiteMarketId(), context.marketId(), context.currency(),
                resolved.values()).ifPresent(marketPrices::add);
        }
        return marketPrices;
    }
}
