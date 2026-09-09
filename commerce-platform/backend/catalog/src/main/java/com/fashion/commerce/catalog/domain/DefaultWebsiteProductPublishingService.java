package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.AttributeService;
import com.fashion.commerce.catalog.api.WebsiteProductPublishingService;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.ProductWebsiteRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
class DefaultWebsiteProductPublishingService implements WebsiteProductPublishingService {

    private final ProductRepository products;
    private final ProductWebsiteRepository publications;
    private final AttributeService attributes;
    private final WebsiteDirectory websites;
    private final CatalogEvents events;

    DefaultWebsiteProductPublishingService(ProductRepository products,
                                           ProductWebsiteRepository publications,
                                           AttributeService attributes,
                                           WebsiteDirectory websites,
                                           CatalogEvents events) {
        this.products = products;
        this.publications = publications;
        this.attributes = attributes;
        this.websites = websites;
        this.events = events;
    }

    @Override
    @Transactional
    public void publish(String productCode, UUID websiteId) {
        attributes.validate(productCode);

        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        requireWebsite(websiteId);

        if (!"ACTIVE".equals(product.getStatus())) {
            product.activate();
        }

        UUID productId = product.getId();
        ProductWebsite publication = publications.findByProductIdAndWebsiteId(productId, websiteId)
            .orElseGet(() -> new ProductWebsite(productId, websiteId));
        publication.publish();
        publications.save(publication);

        events.publishedToWebsite(productId, productCode, websiteId);
    }

    @Override
    @Transactional
    public void unpublish(String productCode, UUID websiteId) {
        UUID productId = requireProduct(productCode);
        publications.findByProductIdAndWebsiteId(productId, websiteId)
            .ifPresent(publication -> {
                publication.unpublish();
                events.unpublishedFromWebsite(productId, productCode, websiteId);
            });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isVisibleIn(String productCode, UUID websiteId) {
        return publications
            .findByProductIdAndWebsiteId(requireProduct(productCode), websiteId)
            .map(ProductWebsite::isVisible)
            .orElse(false);
    }

    private UUID requireProduct(String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code)).getId();
    }

    private void requireWebsite(UUID websiteId) {
        if (!websites.exists(websiteId)) {
            throw BusinessException.notFound("Website", websiteId.toString());
        }
    }
}
