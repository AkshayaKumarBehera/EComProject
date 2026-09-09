package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MediaOperationsService;
import com.fashion.commerce.media.api.MediaConfigurationService;
import com.fashion.commerce.media.api.MediaConfigurationService.UpdateCommand;
import com.fashion.commerce.media.api.MediaConfigurationService.ValidationResult;
import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.media.api.StorageProvider.ConnectivityResult;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAuditQuery;
import com.fashion.commerce.user.api.StaffAuditQuery.AuditPage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Administrator-managed media storage/URL configuration — read, update,
 * dry-run validate, and test the effective storage provider's connectivity.
 * Every write is ADMIN/MEDIA_MANAGER-only (see {@code SecurityConfig}) and
 * fully audited, matching this codebase's usual separation of "everyone can
 * read the platform's own settings, only a narrow role can change them"
 * (compare the currency/store-write split already in place elsewhere).
 */
@RestController
@RequestMapping("/admin/v1/media/configuration")
class MediaConfigurationController {

    private final MediaOperationsService operations;
    private final MediaConfigurationService configuration;
    private final StaffAuditQuery auditQuery;

    MediaConfigurationController(MediaOperationsService operations, MediaConfigurationService configuration,
                                 StaffAuditQuery auditQuery) {
        this.operations = operations;
        this.configuration = configuration;
        this.auditQuery = auditQuery;
    }

    @GetMapping
    MediaConfigurationView effective() {
        return configuration.effective();
    }

    record VariantDimensionsRequest(int width, int height) {}

    record UpdateRequest(
        long expectedVersion,
        String storageProvider, String baseUrl, String cdnUrl, String publicBaseUrl,
        String originalPath, String thumbnailPath, String smallPath, String mediumPath, String largePath,
        Long maxFileSizeBytes, List<String> allowedMimeTypes,
        Map<String, VariantDimensionsRequest> variantSettings,
        String localRootDirectory, String s3Bucket, String s3Region, String s3EndpointOverride,
        Set<String> clearedFields,
        @NotBlank String reason
    ) {
        UpdateCommand toCommand() {
            Map<String, MediaConfigurationView.VariantDimensions> dims = variantSettings == null ? null
                : variantSettings.entrySet().stream().collect(java.util.stream.Collectors.toMap(
                    Map.Entry::getKey, e -> new MediaConfigurationView.VariantDimensions(
                        e.getValue().width(), e.getValue().height())));
            return new UpdateCommand(expectedVersion, storageProvider, baseUrl, cdnUrl, publicBaseUrl,
                originalPath, thumbnailPath, smallPath, mediumPath, largePath, maxFileSizeBytes,
                allowedMimeTypes, dims, localRootDirectory, s3Bucket, s3Region, s3EndpointOverride,
                clearedFields, reason, CurrentStaff.require().id());
        }
    }

    @PutMapping
    MediaConfigurationView update(@Valid @RequestBody UpdateRequest request, HttpServletRequest httpRequest) {
        return operations.updateConfiguration(request.toCommand(), MDC.get("requestId"), httpRequest.getRemoteAddr());
    }

    @PostMapping("/validate")
    ValidationResult validate(@RequestBody UpdateRequest request) {
        return configuration.validate(request.toCommand());
    }

    @PostMapping("/test-connection")
    ConnectivityResult testConnection() {
        return configuration.testConnection();
    }

    @GetMapping("/audit")
    AuditPage audit(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return auditQuery.search("MEDIA_CONFIGURATION", null, null, null, null, null, page, size);
    }
}
