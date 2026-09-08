package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MalwareScanner;
import com.fashion.commerce.shared.config.DynamicConfigService;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MediaValidationServiceTest {

    private static final List<String> ALLOWED = List.of("image/jpeg", "image/png", "application/pdf");
    private static final byte[] JPEG_BYTES = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02};

    private DynamicConfigService dynamicConfig;
    private MalwareScanner malwareScanner;
    private MediaValidationService service;

    @BeforeEach
    void setUp() {
        dynamicConfig = mock(DynamicConfigService.class);
        when(dynamicConfig.get("commerce.environment.name", "local")).thenReturn("local");
        malwareScanner = mock(MalwareScanner.class);
        when(malwareScanner.scan(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
            .thenReturn(new MalwareScanner.ScanResult(true, "clean"));
        service = new MediaValidationService(dynamicConfig, malwareScanner);
    }

    @Test
    void a_well_formed_jpeg_within_limits_passes() {
        service.validateUpload("image/jpeg", JPEG_BYTES, 1_000_000, ALLOWED);
    }

    @Test
    void a_type_outside_the_allowlist_is_rejected() {
        assertThatThrownBy(() -> service.validateUpload("image/gif", JPEG_BYTES, 1_000_000, ALLOWED))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not an allowed media type");
    }

    @Test
    void an_empty_file_is_rejected() {
        assertThatThrownBy(() -> service.validateUpload("image/jpeg", new byte[0], 1_000_000, ALLOWED))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    void a_file_larger_than_the_configured_maximum_is_rejected() {
        assertThatThrownBy(() -> service.validateUpload("image/jpeg", JPEG_BYTES, 2, ALLOWED))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("exceeds");
    }

    @Test
    void content_that_does_not_match_its_declared_type_is_rejected() {
        byte[] notActuallyJpeg = "this is plain text, not a jpeg".getBytes();
        assertThatThrownBy(() -> service.validateUpload("image/jpeg", notActuallyJpeg, 1_000_000, ALLOWED))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("does not match");
    }

    @Test
    void a_pdf_signature_is_accepted_for_its_declared_type() {
        byte[] pdfBytes = "%PDF-1.4 rest of file".getBytes();
        service.validateUpload("application/pdf", pdfBytes, 1_000_000, ALLOWED);
    }

    @Test
    void content_a_malware_scanner_flags_is_rejected() {
        when(malwareScanner.scan(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
            .thenReturn(new MalwareScanner.ScanResult(false, "flagged"));
        assertThatThrownBy(() -> service.validateUpload("image/jpeg", JPEG_BYTES, 1_000_000, ALLOWED))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("security scan");
    }

    @Test
    void filename_sanitization_strips_path_traversal_and_separators() {
        assertThat(service.sanitizeFileName("../../etc/passwd")).doesNotContain("..").doesNotContain("/");
        assertThat(service.sanitizeFileName("some folder/photo name.jpg")).isEqualTo("photo_name.jpg");
        assertThat(service.sanitizeFileName(null)).isEqualTo("file");
    }

    @Test
    void generated_storage_keys_are_namespaced_by_media_type_and_never_reuse_a_name() {
        String first = service.generateStorageKey("PRODUCT_IMAGE", "shirt.jpg");
        String second = service.generateStorageKey("PRODUCT_IMAGE", "shirt.jpg");
        assertThat(first).startsWith("product_image/").endsWith("/shirt.jpg");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void a_configured_url_with_embedded_credentials_is_rejected() {
        List<String> errors = service.validateConfiguredUrl("cdnUrl", "https://user:pass@cdn.example.com", true);
        assertThat(errors).anyMatch(e -> e.contains("credentials"));
    }

    @Test
    void a_configured_url_with_path_traversal_is_rejected() {
        List<String> errors = service.validateConfiguredUrl("baseUrl", "https://example.com/../secret", false);
        assertThat(errors).anyMatch(e -> e.contains("traversal"));
    }

    @Test
    void a_non_http_scheme_is_rejected() {
        List<String> errors = service.validateConfiguredUrl("baseUrl", "ftp://example.com/media", false);
        assertThat(errors).anyMatch(e -> e.contains("http or https"));
    }

    @Test
    void a_blank_url_is_allowed_only_when_the_field_permits_it() {
        assertThat(service.validateConfiguredUrl("cdnUrl", "", true)).isEmpty();
        assertThat(service.validateConfiguredUrl("baseUrl", "", false)).isNotEmpty();
    }

    @Test
    void http_is_rejected_in_production_but_accepted_outside_it() {
        when(dynamicConfig.get("commerce.environment.name", "local")).thenReturn("prod");
        assertThat(service.validateConfiguredUrl("baseUrl", "http://example.com/media", false))
            .anyMatch(e -> e.contains("https in production"));

        when(dynamicConfig.get("commerce.environment.name", "local")).thenReturn("local");
        assertThat(service.validateConfiguredUrl("baseUrl", "http://example.com/media", false)).isEmpty();
    }

    @Test
    void an_internal_network_host_is_rejected_only_in_production() {
        when(dynamicConfig.get("commerce.environment.name", "local")).thenReturn("prod");
        assertThat(service.validateConfiguredUrl("baseUrl", "https://127.0.0.1/media", false))
            .anyMatch(e -> e.contains("internal"));
    }

    @Test
    void mime_types_outside_the_platform_allowlist_are_rejected() {
        List<String> errors = service.validateAllowedMimeTypes(
            List.of("image/jpeg", "application/x-executable"), Set.of("image/jpeg", "image/png"));
        assertThat(errors).hasSize(1);
    }

    @Test
    void variant_dimensions_must_be_positive_and_the_name_supported() {
        Set<String> supported = Set.of("thumbnail", "small", "medium", "large");
        assertThat(service.validateVariantDimensions("thumbnail", 150, 150, supported)).isEmpty();
        assertThat(service.validateVariantDimensions("giant", 150, 150, supported)).isNotEmpty();
        assertThat(service.validateVariantDimensions("thumbnail", 0, 150, supported)).isNotEmpty();
    }
}
