package com.fashion.commerce.it;

import com.fashion.commerce.media.api.MediaConfigurationService;
import com.fashion.commerce.media.api.MediaConfigurationService.UpdateCommand;
import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Configuration precedence, optimistic locking and cache refresh against a
 * real Postgres row — the seeded V22 configuration row in particular, so
 * "no configuration exists yet" is never a state these tests (or production)
 * have to reason about.
 */
class MediaConfigurationIT extends AbstractIntegrationTest {

    @Autowired MediaConfigurationService configuration;
    @Autowired JdbcTemplate jdbc;

    private static final Set<String> EVERY_OVERRIDABLE_FIELD = Set.of(
        "storageProvider", "baseUrl", "cdnUrl", "publicBaseUrl", "originalPath", "thumbnailPath",
        "smallPath", "mediumPath", "largePath", "maxFileSizeBytes", "allowedMimeTypes", "variantSettings",
        "localRootDirectory", "s3Bucket", "s3Region", "s3EndpointOverride");

    /**
     * This row is shared, persistent application state (see TestFixtures'
     * own note on why it is not truncated between tests) — resetting it
     * through the real API, rather than relying on database truncation,
     * keeps this test class self-sufficient regardless of what ran before it.
     *
     * <p>The reset version comes from a raw JDBC read, not
     * {@code configuration.effective()}: a different IT class using its own
     * distinct Spring context (one with {@code @AutoConfigureMockMvc}, say)
     * caches this same physical row independently, and that cache has no way
     * to learn about a write made through a different context. Only a
     * literal query sees the row's actual current version.
     */
    @BeforeEach
    void resetToDefaults() {
        long currentVersion = jdbc.queryForObject("SELECT row_version FROM media_configuration LIMIT 1", Long.class);
        configuration.update(new UpdateCommand(currentVersion, null, null, null, null, null, null,
            null, null, null, null, null, null, null, null, null, null,
            EVERY_OVERRIDABLE_FIELD, "test reset", UUID.randomUUID()));
    }

    @Test
    @DisplayName("with no administrator override, effective values come from application.yml")
    void defaults_come_from_application_properties() {
        MediaConfigurationView effective = configuration.effective();

        assertThat(effective.storageProvider()).isEqualTo("local");
        assertThat(effective.overriddenFields()).isEmpty();
    }

    @Test
    @DisplayName("an update is immediately visible to the next effective() call — no restart needed")
    void update_refreshes_the_cache_immediately() {
        MediaConfigurationView before = configuration.effective();

        configuration.update(command(before.version(), "https://cdn.example.com/media"));

        assertThat(configuration.effective().baseUrl()).isEqualTo("https://cdn.example.com/media");
    }

    @Test
    @DisplayName("two concurrent updates against the same version: the second is rejected as a conflict")
    void concurrent_updates_conflict() {
        MediaConfigurationView before = configuration.effective();
        configuration.update(command(before.version(), "https://first-writer.example.com/media"));

        assertThatThrownBy(() -> configuration.update(command(before.version(), "https://second-writer.example.com/media")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");
    }

    @Test
    @DisplayName("a sequential update against the version the previous update returned succeeds")
    void sequential_updates_with_the_right_version_both_succeed() {
        MediaConfigurationView first = configuration.update(
            command(configuration.effective().version(), "https://first.example.com/media"));

        MediaConfigurationView second = configuration.update(
            command(first.version(), "https://second.example.com/media"));

        assertThat(second.baseUrl()).isEqualTo("https://second.example.com/media");
    }

    @Test
    @DisplayName("an unsafe URL is rejected by validate() without persisting anything")
    void validate_catches_an_unsafe_url_without_persisting() {
        var result = configuration.validate(command(configuration.effective().version(), "not-a-url"));

        assertThat(result.valid()).isFalse();
        assertThat(configuration.effective().baseUrl()).doesNotContain("not-a-url");
    }

    @Test
    @DisplayName("storage provider connectivity can be tested on demand")
    void test_connection_reports_local_storage_as_healthy() {
        assertThat(configuration.testConnection().healthy()).isTrue();
    }

    private UpdateCommand command(long expectedVersion, String baseUrl) {
        return new UpdateCommand(expectedVersion, null, baseUrl, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, Set.of(), "integration test", UUID.randomUUID());
    }
}
