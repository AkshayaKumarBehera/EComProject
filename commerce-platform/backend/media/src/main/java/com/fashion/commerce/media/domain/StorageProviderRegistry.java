package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.StorageProvider;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Picks the active {@link StorageProvider} by {@code media.storage.provider}
 * — the one and only place that name is read. Every business-logic caller
 * (upload, replace, delete, download, connectivity test) goes through
 * {@link #active()} and never names {@code LocalStorageProvider} or
 * {@code S3StorageProvider} directly, so switching providers is a
 * configuration change, not a code change.
 */
@Component
class StorageProviderRegistry {

    private final Map<String, StorageProvider> byName;
    private final MediaProperties properties;

    StorageProviderRegistry(List<StorageProvider> providers, MediaProperties properties) {
        this.byName = providers.stream()
            .collect(Collectors.toMap(StorageProvider::providerName, Function.identity()));
        this.properties = properties;
    }

    StorageProvider active() {
        return forName(properties.storage().provider());
    }

    StorageProvider forName(String providerName) {
        StorageProvider provider = byName.get(providerName);
        if (provider == null) {
            throw BusinessException.unavailable("media.storage_provider_unknown",
                "No storage provider named '" + providerName + "' is registered. If it is "
                + "an external store such as s3, check its integration is switched on.");
        }
        return provider;
    }
}
