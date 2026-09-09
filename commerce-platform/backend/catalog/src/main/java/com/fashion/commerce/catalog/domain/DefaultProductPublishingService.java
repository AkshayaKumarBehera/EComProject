package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.AttributeService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.ProductStoreRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
class DefaultProductPublishingService implements ProductPublishingService {

    private final ProductRepository products;
    private final ProductStoreRepository publications;
    private final AttributeService attributes;
    private final StoreDirectory stores;
    private final CatalogEvents events;

    DefaultProductPublishingService(ProductRepository products,
                                    ProductStoreRepository publications,
                                    AttributeService attributes,
                                    StoreDirectory stores,
                            CatalogEvents events) {
        this.products = products;
        this.publications = publications;
        this.attributes = attributes;
        this.stores = stores;
        this.events = events;
    }

    @Override
    @Transactional
    public void publish(String productCode, String storeCode) {
        attributes.validate(productCode);            // gate, before anything is written

        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));

        // Publishing IS the act of going live, so it performs the lifecycle
        // transition rather than requiring a separate call. Leaving the product
        // in DRAFT while marking it visible produced a product that was published
        // and yet absent from every listing — visible by one rule, hidden by
        // another, with nothing to tell a merchandiser which had won.
        if (!"ACTIVE".equals(product.getStatus())) {
            product.activate();
        }

        UUID productId = product.getId();
        UUID storeId = requireStore(storeCode);

        ProductStore publication = publications.findByProductIdAndStoreId(productId, storeId)
            .orElseGet(() -> new ProductStore(productId, storeId));
        publication.publish();
        publications.save(publication);

        // In this same transaction. A consumer never learns of a product that
        // is not actually visible, and never misses one that is.
        events.published(productId, productCode, storeId, storeCode);
    }

    @Override
    @Transactional
    public void unpublish(String productCode, String storeCode) {
        UUID productId = requireProduct(productCode);
        UUID storeId = requireStore(storeCode);
        publications.findByProductIdAndStoreId(productId, storeId)
            // Only announced when something actually changed: unpublishing a
            // product that was never published is a no-op, and an event for it
            // would have a consumer delete an index entry that never existed.
            .ifPresent(publication -> {
                publication.unpublish();
                events.unpublished(productId, productCode, storeId, storeCode);
            });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isVisibleIn(String productCode, String storeCode) {
        return publications
            .findByProductIdAndStoreId(requireProduct(productCode), requireStore(storeCode))
            .map(ProductStore::isVisible)
            .orElse(false);
    }

    private UUID requireProduct(String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code)).getId();
    }


    private UUID requireStore(String code) {
        return stores.idForCode(code)
            .orElseThrow(() -> BusinessException.notFound("Store", code));
    }
}
