package com.fashion.commerce.media.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The effective configuration (application defaults with administrator
 * overrides layered on top), plus enough to render a Settings screen: which
 * fields are actually overridden, and the optimistic-lock version to send
 * back on save.
 *
 * <p>Never carries a credential or an access key — S3 authentication stays
 * on the AWS SDK's own default credential chain regardless of what this
 * type or the screen that edits it holds. {@code localRootDirectory} is a
 * deliberate, disclosed exception to "never a filesystem path": exposing it
 * here is what lets an administrator repoint local storage without a
 * redeploy, at the cost of trusting {@code MediaValidationService}'s path
 * checks rather than never accepting one at all.
 */
public record MediaConfigurationView(
    long version,
    String storageProvider,
    String baseUrl,
    String cdnUrl,
    String publicBaseUrl,
    String originalPath,
    String thumbnailPath,
    String smallPath,
    String mediumPath,
    String largePath,
    long maxFileSizeBytes,
    List<String> allowedMimeTypes,
    Map<String, VariantDimensions> variantSettings,
    String localRootDirectory,
    String s3Bucket,
    String s3Region,
    String s3EndpointOverride,
    /** Property names currently overridden by an administrator, e.g. "baseUrl", "cdnUrl". */
    List<String> overriddenFields,
    UUID lastUpdatedBy,
    Instant lastUpdatedAt
) {
    public record VariantDimensions(int width, int height) {}
}
