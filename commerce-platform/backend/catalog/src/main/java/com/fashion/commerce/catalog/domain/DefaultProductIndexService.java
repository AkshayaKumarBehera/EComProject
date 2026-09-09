package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.ProductIndexProjection;
import com.fashion.commerce.catalog.api.ProductIndexService;
import com.fashion.commerce.catalog.persistence.ProductIndexRepository;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultProductIndexService implements ProductIndexService {

    private static final String FALLBACK_LOCALE = "en-IN";

    private final ProductIndexRepository projections;
    private final StoreDirectory stores;

    DefaultProductIndexService(ProductIndexRepository projections, StoreDirectory stores) {
        this.projections = projections;
        this.stores = stores;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductIndexProjection> project(Collection<UUID> productIds, UUID storeId) {
        if (productIds.isEmpty()) return List.of();

        // The store decides the currency and the language the document is built
        // in. Indexing in the browser's preferred locale instead would produce a
        // document that varies by whoever triggered the rebuild.
        var store = stores.byId(storeId).orElseThrow();
        String locale = store.defaultLocale() == null ? FALLBACK_LOCALE : store.defaultLocale();
        String currency = store.defaultCurrency();

        var cores = projections.cores(productIds, storeId, currency, locale, FALLBACK_LOCALE);
        if (cores.isEmpty()) return List.of();

        // Only products that survived the price filter are worth the extra reads.
        List<UUID> priced = cores.stream().map(ProductIndexRepository.Core::productId).toList();
        var categories = projections.categories(priced, locale, FALLBACK_LOCALE);
        var collections = projections.collections(priced, storeId, locale, FALLBACK_LOCALE);
        var attributes = projections.attributes(priced, locale, FALLBACK_LOCALE);
        var swatches = projections.swatches(priced);
        var sizes = projections.sizes(priced);
        var variants = projections.variantIds(priced);

        return cores.stream().map(core -> {
            List<String[]> lineage = categories.getOrDefault(core.productId(), List.of());
            List<String[]> range = collections.getOrDefault(core.productId(), List.of());
            return new ProductIndexProjection(core.productId(), core.code(), core.name(),
                core.summary(), core.description(), core.brand(), core.imageKey(),
                swatches.getOrDefault(core.productId(), List.of()),
                sizes.getOrDefault(core.productId(), List.of()),
                lineage.stream().map(pair -> pair[0]).toList(),
                lineage.stream().map(pair -> pair[1]).toList(),
                range.stream().map(pair -> pair[0]).toList(),
                range.stream().map(pair -> pair[1]).toList(),
                attributes.getOrDefault(core.productId(), Map.of()),
                core.priceFrom(), core.priceTo(), core.highestMrp(),
                core.rating(), core.reviewCount(), core.createdAt(),
                variants.getOrDefault(core.productId(), List.of()));
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> publishedIn(UUID storeId) { return projections.publishedIn(storeId); }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> storesPublishing(UUID productId) {
        return projections.storesPublishing(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> allProductIds() { return projections.allProductIds(); }
}
