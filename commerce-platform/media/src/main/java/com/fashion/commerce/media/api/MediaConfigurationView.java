package com.fashion.commerce.media.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The effective configuration (application defaults with administrator
 * overrides layered on top), plus enough to render a Settings screen: which
 * fields are actually overridden, and the optimistic-lock version to send
 * back on save.
 *
 * <p>Never carries a credential, an access key, or a filesystem path —
 * {@code baseUrl}/{@code cdnUrl}/{@code publicBaseUrl} are the only location
 * information this type exposes, and they are URLs by construction.
 */
public record MediaConfigurationView(
    long version,
    String storageProvider,
    String baseUrl,
    String cdnUrl,
    String publicBaseUrl,
    String originalPath,
    String thumbnailPath,
    String smallPath,
    String mediumPath,
    String largePath,
    long maxFileSizeBytes,
    List<String> allowedMimeTypes,
    Map<String, VariantDimensions> variantSettings,
    /** Property names currently overridden by an administrator, e.g. "baseUrl", "cdnUrl". */
    List<String> overriddenFields,
    UUID lastUpdatedBy,
    Instant lastUpdatedAt
) {
    public record VariantDimensions(int width, int height) {}
}
