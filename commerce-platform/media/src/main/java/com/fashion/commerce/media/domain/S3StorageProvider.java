package com.fashion.commerce.media.domain;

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

/**
 * Selected when {@code media.storage.provider=s3}. Credentials come from the
 * AWS SDK's own default credential chain (environment variables, an IAM
 * role, an instance profile) — this class never reads a key or secret out of
 * this application's own configuration, so there is nothing here an API
 * response could ever leak.
 *
 * <p>The {@link S3Client} is built lazily, on first real use, rather than as
 * a Spring bean's constructor work — this provider bean must exist even in a
 * deployment where {@code local} is the active provider and no S3 region or
 * bucket is configured at all, so building the client eagerly would fail
 * application startup for a provider nobody selected.
 */
@Component
class S3StorageProvider implements StorageProvider {

    private static final Logger log = LoggerFactory.getLogger(S3StorageProvider.class);

    private final MediaProperties properties;
    private volatile S3Client client;

    // Explicitly marked: with two constructors present (the second is
    // test-only, see below), Spring cannot infer which one to autowire and
    // otherwise tries a no-arg constructor that does not exist.
    @org.springframework.beans.factory.annotation.Autowired
    S3StorageProvider(MediaProperties properties) { this.properties = properties; }

    /** Test-only: substitutes a mock client, bypassing the real SDK builder entirely. */
    S3StorageProvider(MediaProperties properties, S3Client injectedClient) {
        this.properties = properties;
        this.client = injectedClient;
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

    private String bucket() {
        String bucket = properties.storage().s3().bucket();
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException(
                "media.storage.provider=s3 requires media.storage.s3.bucket to be set");
        }
        return bucket;
    }

    private S3Client client() {
        S3Client existing = client;
        if (existing != null) return existing;
        synchronized (this) {
            if (client == null) {
                var builder = S3Client.builder();
                String region = properties.storage().s3().region();
                if (region != null && !region.isBlank()) builder.region(Region.of(region));
                String endpointOverride = properties.storage().s3().endpointOverride();
                if (endpointOverride != null && !endpointOverride.isBlank()) {
                    builder.endpointOverride(URI.create(endpointOverride));
                }
                client = builder.build();
            }
            return client;
        }
    }
}
