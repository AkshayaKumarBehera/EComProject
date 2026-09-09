package com.fashion.commerce.catalog.api;

import java.util.Map;
import java.util.UUID;

/**
 * One image ready to render.
 *
 * <p>{@code fallback} is exposed rather than hidden so the storefront can decide
 * what to do about it — typically lazy-load it and let a monitor count how often
 * renditions are missing, which is the early warning that the image pipeline has
 * fallen behind.
 *
 * <p>{@code url} stays the one resolved URL for whatever format the caller
 * asked {@code galleryFor} for — unchanged, so nothing existing breaks.
 * {@code variantUrls} is additive: every supported size the underlying media
 * asset resolves to, keyed by name (thumbnail/small/medium/large/original),
 * for a caller that wants a real {@code <picture>}/{@code srcset} instead of
 * one fixed size — see the storefront's {@code ResponsiveMediaComponent}.
 */
public record MediaView(UUID mediaId, String storageKey, String url, String format,
                        Integer width, Integer height, String usage, boolean fallback,
                        Map<String, String> variantUrls) {}
