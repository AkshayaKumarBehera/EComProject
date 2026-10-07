package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.media.api.ObjectStorageSettings;
import org.springframework.stereotype.Component;

/**
 * Media Settings' S3 location, or the deployment default beneath it.
 *
 * <p>Reads the cache rather than {@code MediaConfigurationService}: the
 * service depends on the storage registry, which depends on the S3 adapter,
 * which depends on this — the cache breaks that cycle. It can read as null
 * before anything has warmed it, and then the properties answer.
 */
@Component
class MediaObjectStorageSettings implements ObjectStorageSettings {

    private final MediaProperties properties;
    private final MediaConfigurationCache cache;

    MediaObjectStorageSettings(MediaProperties properties, MediaConfigurationCache cache) {
        this.properties = properties;
        this.cache = cache;
    }

    @Override
    public S3Location s3() {
        MediaConfigurationView effective = cache.get();
        if (effective != null) {
            return new S3Location(effective.s3Bucket(), effective.s3Region(),
                effective.s3EndpointOverride());
        }
        MediaProperties.Storage.S3 s3 = properties.storage().s3();
        return new S3Location(s3.bucket(), s3.region(), s3.endpointOverride());
    }
}
