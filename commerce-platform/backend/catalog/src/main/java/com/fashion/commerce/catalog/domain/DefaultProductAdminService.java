package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.ProductAdminDetail;
import com.fashion.commerce.catalog.api.ProductAdminService;
import com.fashion.commerce.catalog.api.ProductCopy;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.ProductTranslationRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
class DefaultProductAdminService implements ProductAdminService {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final ProductRepository products;
    private final ProductTranslationRepository translations;
    private final CatalogEvents events;

    DefaultProductAdminService(ProductRepository products, ProductTranslationRepository translations,
                               CatalogEvents events) {
        this.products = products;
        this.translations = translations;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductAdminDetail> find(String code) {
        return products.findByCode(code).map(p -> {
            ProductCopy copy = translations.copyOf(p.getId(), DEFAULT_LOCALE);
            return new ProductAdminDetail(p.getId(), p.getCode(), p.getStatus(),
                copy != null ? copy.name() : p.getCode(),
                copy != null ? copy.summary() : null,
                copy != null ? copy.description() : null,
                p.getGender(), p.getAgeGroup(), p.isReturnable());
        });
    }

    @Override
    @Transactional
    public ProductSummary create(String code, ProductDetails details) {
        products.findByCode(code).ifPresent(p -> {
            throw BusinessException.conflict("product.exists", "Product " + code + " already exists");
        });
        // Flushed, not just saved: applyDetails writes product_translation
        // through raw JDBC on the same connection, which needs the product
        // row to actually exist rather than merely be pending in this
        // persistence context.
        Product product = products.saveAndFlush(new Product(code));
        applyDetails(product, details);
        events.changed(product.getId(), code, "created");
        return new ProductSummary(product.getId(), code, details.name(),
            product.getStatus(), product.getGender());
    }

    @Override
    @Transactional
    public void update(String code, ProductDetails details) {
        Product product = require(code);
        applyDetails(product, details);
        events.changed(product.getId(), code, "details");
    }

    @Override
    @Transactional
    public void activate(String code) {
        Product product = require(code);
        product.activate();
        events.changed(product.getId(), code, "status");
    }

    @Override
    @Transactional
    public void archive(String code) {
        Product product = require(code);
        product.archive();
        events.changed(product.getId(), code, "status");
    }

    private void applyDetails(Product product, ProductDetails details) {
        product.setGender(details.gender());
        product.setAgeGroup(details.ageGroup());
        product.setReturnable(details.returnable());
        translations.upsert(product.getId(), DEFAULT_LOCALE,
            details.name(), details.summary(), details.description());
    }

    private Product require(String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }
}
