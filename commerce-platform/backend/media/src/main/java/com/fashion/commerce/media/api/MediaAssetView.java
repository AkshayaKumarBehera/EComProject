package com.fashion.commerce.media.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * One asset as the Media Library, product/category/brand editors, and the
 * storefront's own DTOs all see it — URLs already resolved, never a raw
 * storage key or filesystem path.
 *
 * <p>{@code variantUrls} always has an entry for every supported variant
 * name (plus {@code original}) — a variant not yet generated (or one whose
 * source format {@code MediaVariantService} cannot resize, e.g. WebP or SVG)
 * simply maps to the original's own URL, exactly the fallback the
 * pre-refactor code applied. {@code variantDimensions} carries the real,
 * generated width/height for whichever variants actually exist — a variant
 * absent from this map is one still resolving to the fallback URL, and a
 * caller sizing an {@code <img>} should use {@link #width}/{@link #height}
 * (the original's) for it instead.
 */
public record MediaAssetView(
    UUID id,
    String fileName,
    String mimeType,
    MediaType mediaType,
    MediaStatus status,
    Integer width,
    Integer height,
    Long sizeBytes,
    String altText,
    String title,
    UUID uploadedBy,
    Instant createdAt,
    String storageProvider,
    Map<String, String> variantUrls,
    Map<String, VariantDimensions> variantDimensions
) {
    public record VariantDimensions(int width, int height) {}
}
