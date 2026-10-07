package com.fashion.commerce.media.api;

/**
 * Where media's object store is, right now.
 *
 * <p>Read by the S3 storage adapter in the 3PIntegration module on every call,
 * so a bucket, region or endpoint saved in Media Settings takes effect on the
 * next upload rather than on the next restart. Media owns the answer — its
 * saved settings, falling back to the deployment's {@code media.storage.s3}
 * properties until those have been read.
 */
public interface ObjectStorageSettings {

    S3Location s3();

    /** {@code endpointOverride} is for S3-compatible stores (MinIO, LocalStack); null for AWS. */
    record S3Location(String bucket, String region, String endpointOverride) {}
}
