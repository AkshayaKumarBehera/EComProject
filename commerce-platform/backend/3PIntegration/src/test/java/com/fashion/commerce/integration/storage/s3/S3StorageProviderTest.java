package com.fashion.commerce.integration.storage.s3;

import com.fashion.commerce.media.api.ObjectStorageSettings;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** No real bucket is ever touched — {@link S3Client} is a Mockito mock throughout. */
class S3StorageProviderTest {

    private S3Client mockClient;
    private S3StorageProvider provider;

    @BeforeEach
    void setUp() {
        mockClient = mock(S3Client.class);
        ObjectStorageSettings settings = () ->
            new ObjectStorageSettings.S3Location("media-bucket", "ap-south-1", null);
        provider = new S3StorageProvider(settings, mockClient);
    }

    @Test
    void store_puts_the_object_with_the_given_key_and_content_type() {
        provider.store("products/abc/photo.jpg", "bytes".getBytes(), "image/jpeg");

        var captor = org.mockito.ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(mockClient).putObject(captor.capture(), any(software.amazon.awssdk.core.sync.RequestBody.class));
        assertThat(captor.getValue().bucket()).isEqualTo("media-bucket");
        assertThat(captor.getValue().key()).isEqualTo("products/abc/photo.jpg");
        assertThat(captor.getValue().contentType()).isEqualTo("image/jpeg");
    }

    @Test
    void exists_returns_false_when_the_client_reports_no_such_key() {
        when(mockClient.headObject(any(HeadObjectRequest.class)))
            .thenThrow(NoSuchKeyException.builder().message("not found").build());

        assertThat(provider.exists("missing.jpg")).isFalse();
    }

    @Test
    void exists_returns_true_when_the_head_request_succeeds() {
        when(mockClient.headObject(any(HeadObjectRequest.class)))
            .thenReturn(HeadObjectResponse.builder().build());

        assertThat(provider.exists("present.jpg")).isTrue();
    }

    @Test
    void delete_forwards_the_bucket_and_key() {
        provider.delete("products/abc/photo.jpg");

        var captor = org.mockito.ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(mockClient).deleteObject(captor.capture());
        assertThat(captor.getValue().bucket()).isEqualTo("media-bucket");
        assertThat(captor.getValue().key()).isEqualTo("products/abc/photo.jpg");
    }

    @Test
    void connectivity_check_is_healthy_when_the_bucket_head_succeeds() {
        when(mockClient.headBucket(any(HeadBucketRequest.class))).thenReturn(HeadBucketResponse.builder().build());

        var result = provider.testConnectivity();

        assertThat(result.healthy()).isTrue();
    }

    @Test
    void connectivity_check_reports_unhealthy_without_leaking_the_sdk_exception_detail() {
        when(mockClient.headBucket(any(HeadBucketRequest.class)))
            .thenThrow(S3Exception.builder().message("Access Denied for arn:aws:iam::123456789012:role/secret-role").build());

        var result = provider.testConnectivity();

        assertThat(result.healthy()).isFalse();
        assertThat(result.message()).doesNotContain("123456789012").doesNotContain("secret-role");
    }

    @Test
    void provider_name_matches_the_media_storage_provider_configuration_value() {
        assertThat(provider.providerName()).isEqualTo("s3");
    }

    @Test
    void a_bucket_changed_in_media_settings_applies_to_the_next_call() {
        // Settings are read on every call, so a save in Media Settings needs
        // no restart. Which bucket wins (saved setting over deployment
        // default) is media's rule, tested in MediaObjectStorageSettingsTest.
        var location = new java.util.concurrent.atomic.AtomicReference<>(
            new ObjectStorageSettings.S3Location("first-bucket", "ap-south-1", null));
        S3StorageProvider live = new S3StorageProvider(location::get, mockClient);

        live.store("a.jpg", "bytes".getBytes(), "image/jpeg");
        location.set(new ObjectStorageSettings.S3Location("second-bucket", "ap-south-1", null));
        live.store("b.jpg", "bytes".getBytes(), "image/jpeg");

        var captor = org.mockito.ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(mockClient, org.mockito.Mockito.times(2))
            .putObject(captor.capture(), any(software.amazon.awssdk.core.sync.RequestBody.class));
        assertThat(captor.getAllValues()).extracting(PutObjectRequest::bucket)
            .containsExactly("first-bucket", "second-bucket");
    }
}
