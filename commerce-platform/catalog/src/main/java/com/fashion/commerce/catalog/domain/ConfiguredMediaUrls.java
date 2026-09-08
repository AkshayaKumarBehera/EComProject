package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MediaUrls;
import com.fashion.commerce.media.api.MediaAssetRef;
import com.fashion.commerce.media.api.MediaUrlResolver;
import org.springframework.stereotype.Component;

/**
 * Thin adapter over {@code media.api.MediaUrlResolver} — this class used to
 * build URLs itself from a single static {@code commerce.media.base-url}
 * property; URL resolution (including administrator-configurable overrides,
 * CDN support, and per-variant paths) now lives entirely in the media
 * module. Kept so nothing outside catalog needs to know that moved.
 */
@Component
class ConfiguredMediaUrls implements MediaUrls {

    private final MediaUrlResolver resolver;

    ConfiguredMediaUrls(MediaUrlResolver resolver) { this.resolver = resolver; }

    @Override
    public String urlFor(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) return null;
        return resolver.resolveOriginalUrl(new MediaAssetRef(storageKey, null));
    }
}
