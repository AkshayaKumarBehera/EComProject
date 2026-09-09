package com.fashion.commerce.media.api;

import java.util.Map;

/**
 * The one place a storage key becomes a URL a browser can fetch.
 *
 * <p>Every resolution reads the currently-cached effective configuration
 * (application defaults, administrator overrides layered on top) — never the
 * filesystem, never a hardcoded host. See {@code MediaConfigurationService}
 * for how that snapshot is produced and kept fresh.
 */
public interface MediaUrlResolver {

    /** The master asset's own URL, under the configured {@code original} path. */
    String resolveOriginalUrl(MediaAssetRef asset);

    /**
     * @throws IllegalArgumentException if {@code variant} is not one of the
     *         currently-supported variant names (thumbnail/small/medium/large)
     */
    String resolveVariantUrl(MediaAssetRef asset, String variant);

    /**
     * Every supported variant (plus {@code original}) resolved at once, purely
     * by URL template — this resolver has no way to know whether a given
     * variant was ever actually generated (it only knows storage keys and
     * configured path segments, never the database). {@code
     * MediaAssetView.variantUrls} is <em>not</em> built from this directly:
     * {@code DefaultMediaAssetService} checks each variant's real existence
     * on the loaded entity first, falling back to {@link #resolveOriginalUrl}
     * for one that doesn't exist yet, and calls {@link #resolveVariantUrl}
     * only for the ones that do. This method remains useful wherever a caller
     * genuinely wants the raw template for every name regardless of
     * existence.
     */
    Map<String, String> resolveAllVariantUrls(MediaAssetRef asset);
}
