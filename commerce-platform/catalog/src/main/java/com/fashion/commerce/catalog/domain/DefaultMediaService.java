package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MediaService;
import com.fashion.commerce.catalog.api.MediaUrls;
import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.persistence.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultMediaService implements MediaService {

    private final MediaRepository media;
    private final ProductMediaRepository attachments;
    private final ProductRepository products;
    private final MediaUrls urls;
    private final CatalogEvents events;

    DefaultMediaService(MediaRepository media,
                        ProductMediaRepository attachments,
                        ProductRepository products, MediaUrls urls,
                            CatalogEvents events) {
        this.media = media;
        this.attachments = attachments;
        this.products = products;
        this.urls = urls;
        this.events = events;
    }

    @Override
    @Transactional
    public UUID register(String storageKey, String mimeType, Integer width, Integer height) {
        return media.save(new Media(storageKey, mimeType, width, height)).getId();
    }

    @Override
    @Transactional
    public void addRendition(UUID mediaId, String format, String storageKey,
                             Integer width, Integer height) {
        requireMedia(mediaId).addRendition(format, storageKey, width, height);
    }

    @Override
    @Transactional
    public void attachToProduct(String productCode, UUID variantId, UUID mediaId,
                                String usage, int position) {
        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        attachments.save(new ProductMedia(product.getId(), variantId,
            requireMedia(mediaId), usage, position));
        events.changed(product.getId(), productCode, "media");
    }

    @Override
    @Transactional
    public void detachFromProduct(String productCode, UUID mediaId) {
        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        List<ProductMedia> matches = attachments.findByProductIdAndMedia_Id(product.getId(), mediaId);
        attachments.deleteAll(matches);
        events.changed(product.getId(), productCode, "media");
    }

    @Override
    @Transactional(readOnly = true)
    public List<MediaView> galleryFor(String productCode, UUID variantId, String format) {
        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));

        List<ProductMedia> chosen = variantId == null
            ? List.of()
            : attachments.findByProductIdAndVariantIdOrderByPositionAsc(product.getId(), variantId);

        if (chosen.isEmpty()) {
            chosen = attachments.findByProductIdAndVariantIdIsNullOrderByPositionAsc(product.getId());
        }

        return chosen.stream().map(pm -> {
            var asset = pm.getMedia().asset(format);
            return new MediaView(pm.getMedia().getId(), asset.storageKey(),
                urls.urlFor(asset.storageKey()), asset.format(),
                asset.width(), asset.height(), pm.getUsage(), asset.fallback());
        }).toList();
    }

    private Media requireMedia(UUID id) {
        return media.findById(id).orElseThrow(() -> BusinessException.notFound("Media", id));
    }
}
