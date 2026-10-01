package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MediaService;
import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.api.ProductCopy;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.catalog.api.VariantOption;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.CatalogListingRepository;
import com.fashion.commerce.catalog.persistence.ProductStoreRepository;
import com.fashion.commerce.catalog.persistence.ProductWebsiteRepository;
import com.fashion.commerce.catalog.persistence.ProductTranslationRepository;
import com.fashion.commerce.catalog.persistence.ProductVariantRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * No interface-per-service ceremony: the inventory showed 91% of SAP's service
 * interfaces had exactly one implementation. An interface exists here only
 * because this one IS the published cross-module contract.
 */
@Service
class DefaultProductQueryService implements ProductQueryService {

    private final ProductRepository repository;
    private final ProductVariantRepository variants;
    private final ProductTranslationRepository translations;
    private final CatalogListingRepository listings;
    private final ProductStoreRepository productStores;
    private final ProductWebsiteRepository productWebsites;
    private final com.fashion.commerce.catalog.persistence.ProductMarketRepository productMarkets;
    private final MediaService media;

    DefaultProductQueryService(ProductRepository repository, ProductVariantRepository variants,
                               ProductTranslationRepository translations,
                               CatalogListingRepository listings, ProductStoreRepository productStores,
                               ProductWebsiteRepository productWebsites,
                               com.fashion.commerce.catalog.persistence.ProductMarketRepository productMarkets,
                               MediaService media) {
        this.repository = repository;
        this.variants = variants;
        this.translations = translations;
        this.listings = listings;
        this.productStores = productStores;
        this.productWebsites = productWebsites;
        this.productMarkets = productMarkets;
        this.media = media;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductSummary> findByCode(String code) {
        return repository.findByCode(code).map(this::summarise);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductSummary> findByCodeInStore(String code, UUID storeId) {
        return repository.findByCodeVisibleIn(code, storeId).map(this::summarise);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductSummary> findByCodeInMarket(String code, UUID storeId, UUID marketId) {
        return repository.findByCodeVisibleInMarket(code, storeId, marketId).map(this::summarise);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Set<UUID> withdrawnInMarket(UUID marketId, java.util.Collection<UUID> productIds) {
        if (marketId == null || productIds == null || productIds.isEmpty()) return java.util.Set.of();
        return java.util.Set.copyOf(productMarkets.withdrawnIn(marketId, productIds));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductCopy> copyFor(String code, String locale) {
        return repository.findByCode(code)
            .map(product -> translations.copyOf(product.getId(), locale));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isReturnable(UUID productId) {
        // Absent product reads as non-returnable: refusing a return for something
        // we cannot identify is the safer of the two mistakes.
        return repository.findById(productId).map(Product::isReturnable).orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> sellableVariantIds(String productCode) {
        Product product = repository.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        return variants.findByProductIdAndStatusOrderByPositionAsc(product.getId(), "ACTIVE")
            .stream().map(ProductVariant::getId).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VariantOption> variantsOf(String productCode) {
        Product product = repository.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        return listings.variantOptions(product.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductSummary> findById(UUID productId) {
        return repository.findById(productId).map(this::summarise);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VariantSummary> findVariant(UUID variantId) {
        return variants.findById(variantId).map(v -> {
            Product p = v.getProduct();
                return new VariantSummary(v.getId(), p.getId(), v.getSku(),
                p.getCode(), translations.displayName(p.getId()), p.getTaxClassId(), v.getStatus());
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VariantSummary> findVariantByCode(String code) {
        Optional<VariantSummary> bySku = variants.findBySku(code).map(this::summarise);
        if (bySku.isPresent()) return bySku;

        // Not a SKU, so try it as a style. Only a style with a single variant
        // can be resolved without guessing which size the customer meant.
        return repository.findByCode(code)
            .map(p -> variants.findByProductIdAndStatusOrderByPositionAsc(p.getId(), "ACTIVE"))
            .filter(list -> list.size() == 1)
            .map(list -> summarise(list.getFirst()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> primaryImageUrl(UUID variantId) {
        return variants.findById(variantId)
            .flatMap(v -> media.galleryFor(v.getProduct().getCode(), variantId, "grid")
                .stream().findFirst().map(MediaView::url));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminProductPage findAll(int page, int size, String q) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "code"));
        var result = (q == null || q.isBlank())
            ? repository.findAll(pageable)
            : repository.findByCodeContainingIgnoreCase(q.trim(), pageable);
        List<ProductSummary> items = result.getContent().stream().map(this::summarise).toList();
        return new AdminProductPage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPublicationPage publicationsIn(UUID storeId, int page, int size, String q) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "code"));
        var result = (q == null || q.isBlank())
            ? repository.findAll(pageable)
            : repository.findByCodeContainingIgnoreCase(q.trim(), pageable);
        List<AdminPublicationRow> items = result.getContent().stream()
            .map(p -> {
                var link = productStores.findByProductIdAndStoreId(p.getId(), storeId);
                return new AdminPublicationRow(p.getId(), p.getCode(), translations.displayName(p.getId()),
                    p.getStatus(), link.map(ProductStore::isVisible).orElse(false),
                    link.map(ProductStore::getPublishedAt).orElse(null));
            })
            .toList();
        return new AdminPublicationPage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPublicationPage publicationsInWebsite(UUID websiteId, int page, int size, String q) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "code"));
        var result = (q == null || q.isBlank())
            ? repository.findAll(pageable)
            : repository.findByCodeContainingIgnoreCase(q.trim(), pageable);
        List<AdminPublicationRow> items = result.getContent().stream()
            .map(p -> {
                var link = productWebsites.findByProductIdAndWebsiteId(p.getId(), websiteId);
                return new AdminPublicationRow(p.getId(), p.getCode(), translations.displayName(p.getId()),
                    p.getStatus(), link.map(ProductWebsite::isVisible).orElse(false),
                    link.map(ProductWebsite::getPublishedAt).orElse(null));
            })
            .toList();
        return new AdminPublicationPage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPublicationPage assortmentInMarket(UUID marketId, int page, int size, String q) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "code"));
        var result = (q == null || q.isBlank())
            ? repository.findAll(pageable)
            : repository.findByCodeContainingIgnoreCase(q.trim(), pageable);

        // One query for the page's withdrawals rather than one per row: they are
        // the exception, so the set stays small whatever the catalogue does.
        java.util.Set<UUID> withdrawn = withdrawnInMarket(marketId,
            result.getContent().stream().map(Product::getId).toList());

        List<AdminPublicationRow> items = result.getContent().stream()
            .map(p -> new AdminPublicationRow(p.getId(), p.getCode(),
                translations.displayName(p.getId()), p.getStatus(),
                !withdrawn.contains(p.getId()), null))
            .toList();
        return new AdminPublicationPage(items, result.getTotalElements(), page, size);
    }

    private VariantSummary summarise(com.fashion.commerce.catalog.domain.ProductVariant v) {
        Product p = v.getProduct();
        return new VariantSummary(v.getId(), p.getId(), v.getSku(),
            p.getCode(), translations.displayName(p.getId()), p.getTaxClassId(), v.getStatus());
    }

    private ProductSummary summarise(Product p) {
        return new ProductSummary(p.getId(), p.getCode(), translations.displayName(p.getId()),
            p.getStatus(), p.getGender());
    }
}
