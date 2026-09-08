package com.fashion.commerce.media.domain;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.util.List;
import java.util.Map;

/**
 * The application-configuration layer of media settings — environment
 * variables and {@code application-*.yml}, exactly the {@code media.*} shape
 * documented in {@code MEDIA_CONFIGURATION_IMPLEMENTATION.md}. This is the
 * bottom of the precedence chain: {@code MediaConfigurationService.effective()}
 * layers administrator-managed {@link MediaConfiguration} overrides on top of
 * whatever this record resolves to.
 *
 * <p>Defensive defaults live in the compact constructor rather than relying
 * on every profile to define every nested section — a test context that
 * never sets {@code media.*} at all still gets a working, if minimal,
 * configuration instead of a null nested record and an NPE two calls later.
 */
@ConfigurationProperties(prefix = "media")
public record MediaProperties(Storage storage, Url url, Paths paths, Upload upload, Image image) {

    public MediaProperties {
        storage = storage == null
            ? new Storage("local", new Storage.Local("./media-storage"), new Storage.S3(null, null, null))
            : storage;
        url = url == null ? new Url("/media", "", "/media") : url;
        paths = paths == null
            ? new Paths("original", "thumbnail", "small", "medium", "large")
            : paths;
        upload = upload == null
            ? new Upload(DataSize.ofMegabytes(50), List.of("image/jpeg", "image/png", "image/webp"))
            : upload;
        image = image == null ? new Image(Map.of(
                "thumbnail", new Dimensions(150, 150),
                "small", new Dimensions(320, 320),
                "medium", new Dimensions(768, 768),
                "large", new Dimensions(1440, 1440)))
            : image;
    }

    /**
     * {@code local}/{@code s3} beyond {@code provider} itself are not in the
     * spec's illustrative YAML, but a storage backend cannot function without
     * them: a local filesystem root to write under, and a bucket/region for
     * S3. Credentials are deliberately absent here — S3 auth comes from the
     * AWS SDK's own default credential chain (environment, IAM role,
     * instance profile), never from this application's own configuration, so
     * there is nothing secret in this record for an API response to leak.
     */
    public record Storage(String provider, Local local, S3 s3) {
        public record Local(String rootDirectory) {}
        public record S3(String bucket, String region, String endpointOverride) {}
    }

    /**
     * {@code publicBase} is what {@code MediaUrlResolver} actually uses;
     * {@code base}/{@code cdn} exist so {@code publicBase} can default to
     * whichever is configured. See {@code MediaConfigurationService} for why
     * that fallback is computed in Java rather than the
     * {@code ${media.url.cdn:${media.url.base}}} placeholder the spec
     * sketches — Spring's placeholder resolution only falls back when a
     * property is entirely absent, not when it resolves to an empty string,
     * so a blank (but present) {@code cdn: ""} would not fall back to
     * {@code base} the way the spec's own YAML example intends.
     */
    public record Url(String base, String cdn, String publicBase) {}

    public record Paths(String original, String thumbnail, String small, String medium, String large) {}

    public record Upload(DataSize maxFileSize, List<String> allowedTypes) {}

    public record Image(Map<String, Dimensions> variants) {}

    public record Dimensions(int width, int height) {}
}
