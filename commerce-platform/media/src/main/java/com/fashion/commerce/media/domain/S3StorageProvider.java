package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.media.api.StorageProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.Objects;

/**
 * Selected when {@code media.storage.provider=s3}. Credentials come from the
 * AWS SDK's own default credential chain (environment variables, an IAM
 * role, an instance profile) — this class never reads a key or secret out of
 * this application's own configuration, so there is nothing here an API
 * response could ever leak.
 *
 * <p>Bucket/region/endpoint come from {@link MediaConfigurationCache} (the
 * administrator-overridable effective configuration) rather than
 * {@link MediaProperties} directly, so a Media Settings save takes effect on
 * the very next call — no restart. Depending on the cache bean rather than
 * {@code MediaConfigurationService} itself avoids a real circular
 * dependency: {@code DefaultMediaConfigurationService} depends on
 * {@code StorageProviderRegistry}, which depends on this class. The cache
 * can read as {@code null} before anything has warmed it (see
 * {@code DefaultMediaUrlResolver}'s own note on this) — every accessor here
 * falls back to {@link MediaProperties} in that case, which is exactly
 * correct: "no cached override yet" and "no override configured" mean the
 * same thing to a caller this early.
 */
@Component
class S3StorageProvider implements StorageProvider {

    private static final Logger log = LoggerFactory.getLogger(S3StorageProvider.class);

    private final MediaProperties properties;
    private final MediaConfigurationCache cache;
    /** Bypasses region/endpoint-change detection entirely — a test-injected mock is never rebuilt. */
    private final boolean clientIsInjected;
    private volatile S3Client client;
    /** What the cached {@link #client} was actually built from — a change here forces a rebuild. */
    private volatile String clientBuiltFrom;

    // Explicitly marked: with two constructors present (the second is
    // test-only, see below), Spring cannot infer which one to autowire and
    // otherwise tries a no-arg constructor that does not exist.
    @org.springframework.beans.factory.annotation.Autowired
    S3StorageProvider(MediaProperties properties, MediaConfigurationCache cache) {
        this.properties = properties;
        this.cache = cache;
        this.clientIsInjected = false;
    }

    /** Test-only: substitutes a mock client, bypassing the real SDK builder entirely. */
    S3StorageProvider(MediaProperties properties, MediaConfigurationCache cache, S3Client injectedClient) {
        this.properties = properties;
        this.cache = cache;
        this.client = injectedClient;
        this.clientIsInjected = true;
    }

    @Override
    public String providerName() { return "s3"; }

    @Override
    public void store(String storageKey, byte[] content, String mimeType) {
        client().putObject(PutObjectRequest.builder()
            .bucket(bucket()).key(storageKey).contentType(mimeType).build(),
            RequestBody.fromBytes(content));
    }

    @Override
    public InputStream retrieve(String storageKey) {
        byte[] bytes = client().getObjectAsBytes(GetObjectRequest.builder()
            .bucket(bucket()).key(storageKey).build()).asByteArray();
        return new ByteArrayInputStream(bytes);
    }

    @Override
    public void delete(String storageKey) {
        client().deleteObject(DeleteObjectRequest.builder().bucket(bucket()).key(storageKey).build());
    }

    @Override
    public boolean exists(String storageKey) {
        try {
            client().headObject(HeadObjectRequest.builder().bucket(bucket()).key(storageKey).build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    @Override
    public ConnectivityResult testConnectivity() {
        try {
            client().headBucket(HeadBucketRequest.builder().bucket(bucket()).build());
            return new ConnectivityResult(true, "Bucket is reachable and accessible.");
        } catch (SdkException e) {
            // Deliberately generic: an SdkException's message can echo the
            // request (bucket, region, sometimes a resolved endpoint) — never
            // an access key, since credentials never appear in one, but still
            // more deployment detail than an administrator's screen should show.
            log.warn("S3 connectivity check failed: {}", e.toString());
            return new ConnectivityResult(false, "Bucket is not reachable — check bucket, region and permissions.");
        }
    }

    private MediaConfigurationView effectiveOrNull() { return cache.get(); }

    private String bucket() {
        MediaConfigurationView effective = effectiveOrNull();
        String bucket = effective != null ? effective.s3Bucket() : properties.storage().s3().bucket();
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException(
                "media.storage.provider=s3 requires an S3 bucket to be configured");
        }
        return bucket;
    }

    private String region() {
        MediaConfigurationView effective = effectiveOrNull();
        return effective != null ? effective.s3Region() : properties.storage().s3().region();
    }

    private String endpointOverride() {
        MediaConfigurationView effective = effectiveOrNull();
        return effective != null ? effective.s3EndpointOverride() : properties.storage().s3().endpointOverride();
    }

    /**
     * Rebuilds the client whenever the region/endpoint it was built from no
     * longer matches the current effective configuration — an administrator
     * changing either from Media Settings takes effect on the very next
     * call, not just on the next process restart.
     */
    private S3Client client() {
        if (clientIsInjected) return client;

        String region = region();
        String endpointOverride = endpointOverride();
        String desired = region + "|" + endpointOverride;

        S3Client existing = client;
        if (existing != null && Objects.equals(clientBuiltFrom, desired)) return existing;

        synchronized (this) {
            if (client == null || !Objects.equals(clientBuiltFrom, desired)) {
                var builder = S3Client.builder();
                if (region != null && !region.isBlank()) builder.region(Region.of(region));
                if (endpointOverride != null && !endpointOverride.isBlank()) {
                    builder.endpointOverride(URI.create(endpointOverride));
                }
                client = builder.build();
                clientBuiltFrom = desired;
            }
            return client;
        }
    }
}
