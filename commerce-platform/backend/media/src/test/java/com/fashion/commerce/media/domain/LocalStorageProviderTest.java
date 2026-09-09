package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocalStorageProviderTest {

    @TempDir
    Path tempDir;

    private LocalStorageProvider providerFor(Path root) {
        MediaProperties properties = new MediaProperties(
            new MediaProperties.Storage("local", new MediaProperties.Storage.Local(root.toString()),
                new MediaProperties.Storage.S3(null, null, null)),
            null, null, null, null);
        // An empty cache (never populated) falls back to MediaProperties above.
        return new LocalStorageProvider(properties, new MediaConfigurationCache());
    }

    @Test
    void a_stored_file_can_be_retrieved_byte_for_byte() throws IOException {
        LocalStorageProvider provider = providerFor(tempDir);
        byte[] content = "hello media".getBytes();

        provider.store("products/abc/photo.jpg", content, "image/jpeg");

        try (InputStream in = provider.retrieve("products/abc/photo.jpg")) {
            assertThat(in.readAllBytes()).isEqualTo(content);
        }
    }

    @Test
    void exists_reflects_whether_the_key_was_ever_stored() {
        LocalStorageProvider provider = providerFor(tempDir);
        assertThat(provider.exists("nothing/here.jpg")).isFalse();

        provider.store("nothing/here.jpg", "x".getBytes(), "text/plain");
        assertThat(provider.exists("nothing/here.jpg")).isTrue();
    }

    @Test
    void deleting_a_key_makes_it_no_longer_exist() {
        LocalStorageProvider provider = providerFor(tempDir);
        provider.store("to-delete.jpg", "x".getBytes(), "text/plain");

        provider.delete("to-delete.jpg");

        assertThat(provider.exists("to-delete.jpg")).isFalse();
    }

    @Test
    void connectivity_check_reports_healthy_for_a_writable_directory() {
        LocalStorageProvider provider = providerFor(tempDir.resolve("nested"));
        var result = provider.testConnectivity();
        assertThat(result.healthy()).isTrue();
    }

    @Test
    void provider_name_matches_the_media_storage_provider_configuration_value() {
        assertThat(providerFor(tempDir).providerName()).isEqualTo("local");
    }

    @Test
    void an_administrator_override_directory_wins_over_the_application_default(@TempDir Path overrideDir) {
        MediaProperties properties = new MediaProperties(
            new MediaProperties.Storage("local", new MediaProperties.Storage.Local(tempDir.toString()),
                new MediaProperties.Storage.S3(null, null, null)),
            null, null, null, null);
        MediaConfigurationCache cache = new MediaConfigurationCache();
        cache.set(new MediaConfigurationView(1, "local", "http://localhost:8080/media", "", "http://localhost:8080/media",
            "original", "thumbnail", "small", "medium", "large", 50_000_000,
            List.of("image/jpeg"), Map.of(), overrideDir.toString(), null, null, null,
            List.of("localRootDirectory"), null, null));
        LocalStorageProvider provider = new LocalStorageProvider(properties, cache);

        provider.store("photo.jpg", "content".getBytes(), "image/jpeg");

        assertThat(overrideDir.resolve("photo.jpg")).exists();
        assertThat(tempDir.resolve("photo.jpg")).doesNotExist();
    }
}
