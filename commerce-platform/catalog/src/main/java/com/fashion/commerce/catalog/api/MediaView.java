package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * One image ready to render.
 *
 * <p>{@code fallback} is exposed rather than hidden so the storefront can decide
 * what to do about it — typically lazy-load it and let a monitor count how often
 * renditions are missing, which is the early warning that the image pipeline has
 * fallen behind.
 */
public record MediaView(UUID mediaId, String storageKey, String url, String format,
                        Integer width, Integer height, String usage, boolean fallback) {}
