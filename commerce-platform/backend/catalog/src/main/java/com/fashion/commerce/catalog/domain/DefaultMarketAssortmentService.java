package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MarketAssortmentService;
import com.fashion.commerce.catalog.persistence.ProductMarketRepository;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
class DefaultMarketAssortmentService implements MarketAssortmentService {

    private final ProductRepository products;
    private final ProductMarketRepository assortment;
    private final CatalogEvents events;

    DefaultMarketAssortmentService(ProductRepository products, ProductMarketRepository assortment,
                                   CatalogEvents events) {
        this.products = products;
        this.assortment = assortment;
        this.events = events;
    }

    @Override
    @Transactional
    public void withdraw(String productCode, UUID marketId, String actor) {
        UUID productId = require(productCode);
        ProductMarketId id = new ProductMarketId(productId, marketId);
        ProductMarket row = assortment.findById(id).orElseGet(() -> new ProductMarket(id));
        row.withdraw(actor, Instant.now());
        assortment.save(row);
        events.withdrawnFromMarket(productId, productCode, marketId);
    }

    @Override
    @Transactional
    public void restore(String productCode, UUID marketId) {
        UUID productId = require(productCode);
        // Absence means available, so restoring deletes the row rather than
        // flipping it back to true. A lingering available=true row would say
        // the same thing in a second way, and the two would have to agree
        // forever.
        assortment.findById(new ProductMarketId(productId, marketId))
            .ifPresent(assortment::delete);
        events.restoredToMarket(productId, productCode, marketId);
    }

    private UUID require(String productCode) {
        return products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode))
            .getId();
    }
}
