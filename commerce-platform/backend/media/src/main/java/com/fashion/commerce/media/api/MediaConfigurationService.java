package com.fashion.commerce.media.api;

import com.fashion.commerce.media.api.StorageProvider.ConnectivityResult;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reads and updates the administrator-managed layer of media configuration.
 *
 * <p>{@link #effective()} always returns application defaults merged with
 * whatever an administrator has overridden — it is the only thing
 * {@code MediaUrlResolver} and upload validation ever consult, via the cache
 * this service refreshes on every successful {@link #update}.
 *
 * <p>Optimistic locking: {@code update} throws
 * {@link com.fashion.commerce.shared.error.BusinessException} (CONFLICT) when
 * {@code UpdateCommand.expectedVersion} does not match the stored version —
 * two administrators editing at once must not silently clobber each other.
 */
public interface MediaConfigurationService {

    record UpdateCommand(
        long expectedVersion,
        String storageProvider, String baseUrl, String cdnUrl, String publicBaseUrl,
        String originalPath, String thumbnailPath, String smallPath, String mediumPath, String largePath,
        Long maxFileSizeBytes, List<String> allowedMimeTypes,
        Map<String, MediaConfigurationView.VariantDimensions> variantSettings,
        /**
         * Where bytes live for the {@code local}/{@code s3} provider
         * respectively — never a credential; S3 auth stays on the SDK's own
         * default credential chain regardless of what is set here.
         */
        String localRootDirectory, String s3Bucket, String s3Region, String s3EndpointOverride,
        /** Fields to explicitly reset to the application default rather than leave unchanged. */
        Set<String> clearedFields,
        String reason, UUID updatedBy
    ) {}

    record ValidationResult(boolean valid, List<String> errors, List<String> warnings) {}

    MediaConfigurationView effective();

    /** Dry run: the same checks {@link #update} applies, without persisting anything. */
    ValidationResult validate(UpdateCommand command);

    MediaConfigurationView update(UpdateCommand command);

    /** Probes the effective storage provider only — never returns a credential. */
    ConnectivityResult testConnection();
}
