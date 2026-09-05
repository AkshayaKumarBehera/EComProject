package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.UUID;

public interface MediaService {

    UUID register(String storageKey, String mimeType, Integer width, Integer height);

    void addRendition(UUID mediaId, String format, String storageKey, Integer width, Integer height);

    void attachToProduct(String productCode, UUID variantId, UUID mediaId, String usage, int position);

    /**
     * The gallery for a variant, in the requested rendition format.
     *
     * <p>Variant-specific images win outright when present; otherwise the
     * style-level gallery is returned. Mixing the two would show the navy kurta
     * next to a photo of the red one.
     */
    List<MediaView> galleryFor(String productCode, UUID variantId, String format);
}
