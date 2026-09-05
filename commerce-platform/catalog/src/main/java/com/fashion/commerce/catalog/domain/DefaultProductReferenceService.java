package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.ProductReferenceService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.catalog.persistence.ProductReferenceRepository;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.ProductTranslationRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class DefaultProductReferenceService implements ProductReferenceService {

    private static final List<String> TYPES =
        List.of("CROSS_SELL", "UP_SELL", "SIMILAR", "COMPLETE_THE_LOOK", "ACCESSORY");

    private final ProductRepository products;
    private final ProductReferenceRepository references;
    private final ProductTranslationRepository translations;
    private final CatalogEvents events;

    DefaultProductReferenceService(ProductRepository products,
                                   ProductReferenceRepository references,
                                   ProductTranslationRepository translations,
                            CatalogEvents events) {
        this.products = products;
        this.references = references;
        this.translations = translations;
        this.events = events;
    }

    @Override
    @Transactional
    public void link(String sourceCode, String targetCode, String referenceType, int position) {
        if (!TYPES.contains(referenceType)) {
            throw BusinessException.unprocessable("reference.unknown_type",
                "Unknown reference type " + referenceType);
        }
        // The database only has a UNIQUE constraint here, so nothing stops a
        // product recommending itself. An infinite "you may also like: this" is
        // the sort of thing that ships and then embarrasses everyone.
        if (sourceCode.equals(targetCode)) {
            throw BusinessException.unprocessable("reference.self",
                "A product cannot reference itself: " + sourceCode);
        }

        Product source = require(sourceCode);
        Product target = require(targetCode);

        references.findBySourceProductIdAndTargetProductIdAndReferenceType(
                source.getId(), target.getId(), referenceType)
            .ifPresentOrElse(
                existing -> { throw BusinessException.conflict("reference.exists",
                    "%s already references %s as %s".formatted(sourceCode, targetCode, referenceType)); },
                () -> {
                    references.save(new ProductReference(
                        source.getId(), target.getId(), referenceType, position));
                    events.changed(source.getId(), sourceCode, "references");
                });
    }

    @Override
    @Transactional
    public void unlink(String sourceCode, String targetCode, String referenceType) {
        references.findBySourceProductIdAndTargetProductIdAndReferenceType(
                require(sourceCode).getId(), require(targetCode).getId(), referenceType)
            .ifPresent(reference -> {
                reference.deactivate();
                events.changed(require(sourceCode).getId(), sourceCode, "references");
            });
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductSummary> referencesOf(String sourceCode, String referenceType) {
        return references
            .findBySourceProductIdAndReferenceTypeAndActiveTrueOrderByPositionAsc(
                require(sourceCode).getId(), referenceType)
            .stream()
            .map(r -> products.findById(r.getTargetProductId()).orElseThrow())
            .map(p -> new ProductSummary(p.getId(), p.getCode(),
                translations.displayName(p.getId()), p.getStatus(), p.getGender()))
            .toList();
    }

    private Product require(String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }
}
