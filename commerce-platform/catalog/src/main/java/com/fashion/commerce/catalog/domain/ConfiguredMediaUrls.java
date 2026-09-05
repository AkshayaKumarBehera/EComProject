package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MediaUrls;
import org.springframework.stereotype.Component;

@Component
class ConfiguredMediaUrls implements MediaUrls {

    private final MediaProperties properties;

    ConfiguredMediaUrls(MediaProperties properties) { this.properties = properties; }

    @Override
    public String urlFor(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) return null;
        // Keys are stored without a leading slash, but tolerating one costs a
        // line and saves a class of "why is this a 404" investigations.
        String key = storageKey.startsWith("/") ? storageKey.substring(1) : storageKey;
        return properties.baseUrl() + "/" + key;
    }
}
