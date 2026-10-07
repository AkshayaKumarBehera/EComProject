package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Which S3 location media hands the storage adapter. */
class MediaObjectStorageSettingsTest {

    private MediaConfigurationCache cache;
    private MediaObjectStorageSettings settings;

    @BeforeEach
    void setUp() {
        MediaProperties properties = new MediaProperties(
            new MediaProperties.Storage("s3", new MediaProperties.Storage.Local("./unused"),
                new MediaProperties.Storage.S3("media-bucket", "ap-south-1", null)),
            null, null, null, null);
        cache = new MediaConfigurationCache();
        settings = new MediaObjectStorageSettings(properties, cache);
    }

    @Test
    void the_deployment_default_applies_until_settings_are_read() {
        // An empty cache is the "not warmed yet" case: no override is known.
        assertThat(settings.s3().bucket()).isEqualTo("media-bucket");
        assertThat(settings.s3().region()).isEqualTo("ap-south-1");
    }

    @Test
    void an_administrator_override_bucket_wins_over_the_application_default() {
        cache.set(new MediaConfigurationView(1, "s3", "http://localhost:8080/media", "", "http://localhost:8080/media",
            "original", "thumbnail", "small", "medium", "large", 50_000_000,
            List.of("image/jpeg"), Map.of(), "./unused", "admin-overridden-bucket", "ap-south-1", null,
            List.of("s3Bucket"), null, null));

        assertThat(settings.s3().bucket()).isEqualTo("admin-overridden-bucket");
    }
}
