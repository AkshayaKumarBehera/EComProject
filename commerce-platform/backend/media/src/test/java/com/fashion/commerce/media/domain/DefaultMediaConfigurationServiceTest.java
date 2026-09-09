package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MalwareScanner;
import com.fashion.commerce.media.api.MediaConfigurationService.UpdateCommand;
import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.media.api.StorageProvider;
import com.fashion.commerce.media.persistence.MediaConfigurationRepository;
import com.fashion.commerce.shared.config.DynamicConfigService;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DefaultMediaConfigurationServiceTest {

    /** Simulates real JPA behaviour a plain mock can't: id assignment and version increment on save. */
    private final AtomicReference<MediaConfiguration> stored = new AtomicReference<>();
    private MediaConfigurationRepository repository;
    private DefaultMediaConfigurationService service;

    private MediaProperties defaults() {
        return new MediaProperties(
            new MediaProperties.Storage("local", new MediaProperties.Storage.Local("./media-storage"),
                new MediaProperties.Storage.S3(null, null, null)),
            new MediaProperties.Url("http://localhost:8080/media", "", "http://localhost:8080/media"),
            new MediaProperties.Paths("original", "thumbnail", "small", "medium", "large"),
            new MediaProperties.Upload(DataSize.ofMegabytes(50), List.of("image/jpeg", "image/png")),
            new MediaProperties.Image(Map.of("thumbnail", new MediaProperties.Dimensions(150, 150))));
    }

    @BeforeEach
    void setUp() {
        // Mirrors V22's seed row: production never reaches "no row exists"
        // (see that migration's own comment on why), so tests shouldn't
        // exercise that state as if it were the normal starting point either.
        MediaConfiguration seed = new MediaConfiguration();
        stamp(seed, 0L);
        stored.set(seed);

        repository = mock(MediaConfigurationRepository.class);
        when(repository.findFirstByOrderByCreatedAtAsc()).thenAnswer(inv -> Optional.ofNullable(stored.get()));
        when(repository.save(any())).thenAnswer(inv -> {
            MediaConfiguration c = inv.getArgument(0);
            long nextVersion = getId(c) == null ? 0L : getRowVersion(c) + 1;
            stamp(c, nextVersion);
            stored.set(c);
            return c;
        });

        DynamicConfigService dynamicConfig = mock(DynamicConfigService.class);
        when(dynamicConfig.get("commerce.environment.name", "local")).thenReturn("local");
        MalwareScanner scanner = mock(MalwareScanner.class);
        when(scanner.scan(any(), any())).thenReturn(new MalwareScanner.ScanResult(true, "clean"));

        StorageProvider local = mock(StorageProvider.class);
        when(local.providerName()).thenReturn("local");
        when(local.testConnectivity()).thenReturn(new StorageProvider.ConnectivityResult(true, "ok"));
        StorageProvider s3 = mock(StorageProvider.class);
        when(s3.providerName()).thenReturn("s3");
        StorageProviderRegistry registry = new StorageProviderRegistry(List.of(local, s3), defaults());

        MediaValidationService validation = new MediaValidationService(dynamicConfig, scanner);
        service = new DefaultMediaConfigurationService(repository, defaults(), validation, registry, new MediaConfigurationCache());
    }

    @Test
    void with_no_administrator_override_effective_returns_application_defaults() {
        MediaConfigurationView view = service.effective();

        assertThat(view.baseUrl()).isEqualTo("http://localhost:8080/media");
        assertThat(view.storageProvider()).isEqualTo("local");
        assertThat(view.version()).isZero();
        assertThat(view.overriddenFields()).isEmpty();
    }

    @Test
    void updating_a_field_makes_it_the_effective_value_and_marks_it_overridden() {
        MediaConfigurationView updated = service.update(updateCommand(0, "https://cdn.example.com/media"));

        assertThat(updated.baseUrl()).isEqualTo("https://cdn.example.com/media");
        assertThat(updated.overriddenFields()).contains("baseUrl");
    }

    @Test
    void a_second_update_against_the_version_the_first_returned_succeeds() {
        MediaConfigurationView first = service.update(updateCommand(0, "https://cdn.example.com/media"));

        MediaConfigurationView second = service.update(updateCommand(first.version(), "https://cdn2.example.com/media"));

        assertThat(second.baseUrl()).isEqualTo("https://cdn2.example.com/media");
    }

    @Test
    void an_update_with_a_stale_version_is_rejected_as_a_conflict() {
        service.update(updateCommand(0, "https://cdn.example.com/media")); // now at version 1

        assertThatThrownBy(() -> service.update(updateCommand(0, "https://stale.example.com/media")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");
    }

    @Test
    void an_invalid_url_is_rejected_before_anything_is_persisted() {
        assertThatThrownBy(() -> service.update(updateCommand(0, "ftp://not-http-or-https.example.com")))
            .isInstanceOf(BusinessException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void a_disallowed_mime_type_override_is_rejected() {
        UpdateCommand command = new UpdateCommand(0, null, null, null, null, null, null, null, null, null,
            null, List.of("application/x-msdownload"), null, null, null, null, null, Set.of(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> service.update(command)).isInstanceOf(BusinessException.class);
    }

    @Test
    void a_relative_local_directory_is_rejected() {
        UpdateCommand command = new UpdateCommand(0, "local", null, null, null, null, null, null, null, null,
            null, null, null, "relative/path", null, null, null, Set.of(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> service.update(command))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("absolute");
    }

    @Test
    void a_local_directory_containing_traversal_is_rejected() {
        UpdateCommand command = new UpdateCommand(0, "local", null, null, null, null, null, null, null, null,
            null, null, null, "/var/data/../../etc", null, null, null, Set.of(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> service.update(command))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("traversal");
    }

    @Test
    void a_system_root_local_directory_is_rejected() {
        UpdateCommand command = new UpdateCommand(0, "local", null, null, null, null, null, null, null, null,
            null, null, null, "/etc", null, null, null, Set.of(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> service.update(command))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("system root");
    }

    @Test
    void a_valid_absolute_local_directory_is_accepted_and_becomes_effective() {
        UpdateCommand command = new UpdateCommand(0, "local", null, null, null, null, null, null, null, null,
            null, null, null, "/var/data/kala-media", null, null, null, Set.of(), "moving storage", UUID.randomUUID());

        MediaConfigurationView updated = service.update(command);

        assertThat(updated.localRootDirectory()).isEqualTo("/var/data/kala-media");
        assertThat(updated.overriddenFields()).contains("localRootDirectory");
    }

    @Test
    void an_invalid_s3_bucket_name_is_rejected() {
        UpdateCommand command = new UpdateCommand(0, "s3", null, null, null, null, null, null, null, null,
            null, null, null, null, "Not_A_Valid_Bucket!", null, null, Set.of(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> service.update(command)).isInstanceOf(BusinessException.class);
    }

    @Test
    void an_invalid_aws_region_is_rejected() {
        UpdateCommand command = new UpdateCommand(0, "s3", null, null, null, null, null, null, null, null,
            null, null, null, null, "kala-bucket", "not-a-region", null, Set.of(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> service.update(command)).isInstanceOf(BusinessException.class);
    }

    @Test
    void a_valid_s3_location_switches_the_admin_over_from_local_to_s3() {
        UpdateCommand command = new UpdateCommand(0, "s3", null, null, null, null, null, null, null, null,
            null, null, null, null, "kala-product-media", "ap-south-1", null, Set.of(),
            "switching to S3", UUID.randomUUID());

        MediaConfigurationView updated = service.update(command);

        assertThat(updated.storageProvider()).isEqualTo("s3");
        assertThat(updated.s3Bucket()).isEqualTo("kala-product-media");
        assertThat(updated.s3Region()).isEqualTo("ap-south-1");
    }

    /**
     * Regression: the Backoffice form submits every field's current value on
     * every save, not just the ones an admin touched — so switching to
     * {@code local} while the never-touched S3 fields still hold their
     * loaded, blank-string defaults (not {@code null}) must not fail
     * validation for those unrelated, inactive fields.
     */
    @Test
    void switching_to_local_with_blank_untouched_s3_fields_is_accepted() {
        UpdateCommand command = new UpdateCommand(0, "local", null, null, null, null, null, null, null, null,
            null, null, null, "/var/data/kala-media", "", "", "", Set.of(), "switching to local", UUID.randomUUID());

        MediaConfigurationView updated = service.update(command);

        assertThat(updated.storageProvider()).isEqualTo("local");
        assertThat(updated.localRootDirectory()).isEqualTo("/var/data/kala-media");
    }

    @Test
    void switching_to_s3_with_blank_untouched_local_directory_is_accepted() {
        UpdateCommand command = new UpdateCommand(0, "s3", null, null, null, null, null, null, null, null,
            null, null, null, "", "kala-product-media", "ap-south-1", "", Set.of(), "switching to s3", UUID.randomUUID());

        MediaConfigurationView updated = service.update(command);

        assertThat(updated.storageProvider()).isEqualTo("s3");
        assertThat(updated.s3Bucket()).isEqualTo("kala-product-media");
    }

    @Test
    void clearing_a_field_reverts_it_to_the_application_default() {
        MediaConfigurationView first = service.update(updateCommand(0, "https://cdn.example.com/media"));

        UpdateCommand clear = new UpdateCommand(first.version(), null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, Set.of("baseUrl"), "revert", UUID.randomUUID());
        MediaConfigurationView reverted = service.update(clear);

        assertThat(reverted.baseUrl()).isEqualTo("http://localhost:8080/media");
        assertThat(reverted.overriddenFields()).doesNotContain("baseUrl");
    }

    @Test
    void validate_reports_errors_without_persisting_anything() {
        var result = service.validate(updateCommand(0, "not a url"));

        assertThat(result.valid()).isFalse();
        assertThat(result.errors()).isNotEmpty();
        verify(repository, never()).save(any());
    }

    @Test
    void test_connection_delegates_to_the_effective_storage_providers_own_check() {
        assertThat(service.testConnection().healthy()).isTrue();
    }

    private UpdateCommand updateCommand(long expectedVersion, String baseUrl) {
        return new UpdateCommand(expectedVersion, null, baseUrl, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, Set.of(), "operator requested change", UUID.randomUUID());
    }

    private UUID getId(MediaConfiguration entity) {
        return entity.getId();
    }

    private long getRowVersion(MediaConfiguration entity) {
        return entity.getRowVersion();
    }

    /** Mimics what a real JPA save does: assigns an id on first insert, and increments the version column. */
    private void stamp(MediaConfiguration entity, long version) {
        try {
            if (entity.getId() == null) {
                var idField = com.fashion.commerce.shared.domain.BaseEntity.class.getDeclaredField("id");
                idField.setAccessible(true);
                idField.set(entity, UUID.randomUUID());
            }
            var versionField = com.fashion.commerce.shared.domain.BaseEntity.class.getDeclaredField("rowVersion");
            versionField.setAccessible(true);
            versionField.set(entity, version);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
