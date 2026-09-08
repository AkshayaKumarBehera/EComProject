package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MalwareScanner;
import com.fashion.commerce.shared.config.DynamicConfigService;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Every upload and configuration-update safety check in one place, so
 * {@code DefaultMediaAssetService} and {@code DefaultMediaConfigurationService}
 * both call the same rules rather than re-implementing them.
 *
 * <p>Dimension ceilings ({@link #MAX_DIMENSION_PIXELS}) are not a configured
 * property — the spec's own {@code media.*} shape has no key for them — but a
 * decompression-bomb-sized image (a tiny file that decodes to gigapixels) is
 * a real resource-exhaustion vector for {@link MediaVariantService}, so a
 * conservative hardcoded ceiling guards it regardless of what an
 * administrator sets elsewhere.
 */
@Service
class MediaValidationService {

    static final int MAX_DIMENSION_PIXELS = 12_000;

    /** The ceiling an administrator's {@code allowedMimeTypes} override may draw from — matches {@code media.upload.allowed-types}'s own default set. */
    static final Set<String> PLATFORM_MIME_ALLOWLIST = Set.of(
        "image/jpeg", "image/png", "image/webp", "image/svg+xml", "video/mp4", "application/pdf");

    static final Set<String> SUPPORTED_VARIANT_NAMES = Set.of("thumbnail", "small", "medium", "large");

    /** First bytes that must be present for the declared MIME type — real content, not merely a matching extension or header claim. */
    private static final Set<String> SIGNATURE_CHECKED_TYPES =
        Set.of("image/jpeg", "image/png", "image/webp", "application/pdf", "video/mp4");

    private final DynamicConfigService dynamicConfig;
    private final MalwareScanner malwareScanner;

    MediaValidationService(DynamicConfigService dynamicConfig, MalwareScanner malwareScanner) {
        this.dynamicConfig = dynamicConfig;
        this.malwareScanner = malwareScanner;
    }

    /**
     * @throws BusinessException (BAD_REQUEST) on the first violation found —
     *         type, size, signature, dimensions, and malware, in that order,
     *         since checking a signature on an already-oversized buffer is
     *         wasted work.
     */
    void validateUpload(String contentType, byte[] content, long maxFileSizeBytes,
                        List<String> allowedMimeTypes) {
        if (contentType == null || !allowedMimeTypes.contains(contentType)) {
            throw BusinessException.badRequest("media.unsupported_type",
                "'" + contentType + "' is not an allowed media type");
        }
        if (content == null || content.length == 0) {
            throw BusinessException.badRequest("media.empty_file", "The uploaded file is empty");
        }
        if (content.length > maxFileSizeBytes) {
            throw BusinessException.badRequest("media.file_too_large",
                "The uploaded file exceeds the configured maximum size");
        }
        if (SIGNATURE_CHECKED_TYPES.contains(contentType) && !matchesSignature(contentType, content)) {
            throw BusinessException.badRequest("media.signature_mismatch",
                "The file's content does not match its declared type");
        }
        validateDimensionsIfImage(contentType, content);

        MalwareScanner.ScanResult scan = malwareScanner.scan(content, contentType);
        if (!scan.clean()) {
            throw BusinessException.badRequest("media.malware_detected", "The uploaded file failed a security scan");
        }
    }

    /** Best-effort: {@code null} for a non-image or an undecodable buffer — same "store it anyway" stance as the pre-refactor code. */
    int[] readDimensions(byte[] content) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
            return image == null ? new int[]{-1, -1} : new int[]{image.getWidth(), image.getHeight()};
        } catch (IOException e) {
            return new int[]{-1, -1};
        }
    }

    /**
     * Strips directory separators and traversal sequences, keeping only a
     * safe base name — the sanitized name is used for display and as part of
     * a server-generated storage key, never as a path on its own.
     */
    String sanitizeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) return "file";
        String base = originalFilename.replace('\\', '/');
        int lastSlash = base.lastIndexOf('/');
        if (lastSlash >= 0) base = base.substring(lastSlash + 1);
        base = base.replace("..", "").replaceAll("[^A-Za-z0-9._-]", "_");
        return base.isBlank() ? "file" : base;
    }

    /**
     * The only storage key any caller ever sees — always server-generated,
     * so a {@link com.fashion.commerce.media.api.StorageProvider} can trust
     * it without re-validating a client-supplied path.
     */
    String generateStorageKey(String mediaType, String sanitizedFileName) {
        return mediaType.toLowerCase(Locale.ROOT) + "/" + UUID.randomUUID() + "/" + sanitizedFileName;
    }

    /**
     * Configuration URL checks shared by {@code DefaultMediaConfigurationService}'s
     * validate/update path. Errors are collected rather than thrown, so a
     * Settings-screen save can report every problem in one response instead
     * of one round trip per field.
     */
    List<String> validateConfiguredUrl(String fieldName, String url, boolean allowBlank) {
        List<String> errors = new ArrayList<>();
        if (url == null || url.isBlank()) {
            if (!allowBlank) errors.add(fieldName + " must not be blank");
            return errors;
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            errors.add(fieldName + " is not a valid URL");
            return errors;
        }
        if (uri.getUserInfo() != null) {
            errors.add(fieldName + " must not contain embedded credentials");
        }
        if (url.contains("..")) {
            errors.add(fieldName + " must not contain path traversal sequences");
        }
        String scheme = uri.getScheme();
        boolean isProd = isProductionEnvironment();
        if (scheme == null || !(scheme.equals("http") || scheme.equals("https"))) {
            errors.add(fieldName + " must use the http or https scheme");
        } else if (isProd && !scheme.equals("https")) {
            errors.add(fieldName + " must use https in production");
        }
        if (isProd && uri.getHost() != null && pointsAtInternalNetwork(uri.getHost())) {
            errors.add(fieldName + " must not point at an internal/private network address in production");
        }
        return errors;
    }

    List<String> validateAllowedMimeTypes(List<String> mimeTypes, Set<String> platformAllowlist) {
        List<String> errors = new ArrayList<>();
        for (String type : mimeTypes) {
            if (!platformAllowlist.contains(type)) {
                errors.add("'" + type + "' is not on the platform's approved MIME type allowlist");
            }
        }
        return errors;
    }

    List<String> validateVariantDimensions(String variantName, int width, int height, Set<String> supportedVariants) {
        List<String> errors = new ArrayList<>();
        if (!supportedVariants.contains(variantName)) {
            errors.add("'" + variantName + "' is not a supported variant name");
        }
        if (width <= 0 || height <= 0) {
            errors.add("Variant '" + variantName + "' dimensions must be positive");
        }
        return errors;
    }

    private boolean isProductionEnvironment() {
        return "prod".equals(dynamicConfig.get("commerce.environment.name", "local"));
    }

    /**
     * A best-effort SSRF guard on an administrator-supplied URL, not a
     * general-purpose one: resolves the host once, at validation time, and
     * rejects loopback/link-local/site-local ranges. It cannot defend against
     * DNS rebinding after the check passes — the configured URL is only ever
     * used to build response strings, never fetched server-side, which is
     * what actually closes the SSRF risk this class is guarding against.
     */
    private boolean pointsAtInternalNetwork(String host) {
        try {
            InetAddress address = InetAddress.getByName(host);
            return address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress();
        } catch (UnknownHostException e) {
            // An unresolvable host is a DNS problem, not a network-boundary one.
            return false;
        }
    }

    private void validateDimensionsIfImage(String contentType, byte[] content) {
        if (!contentType.startsWith("image/") || contentType.equals("image/svg+xml")) return;
        int[] dimensions = readDimensions(content);
        if (dimensions[0] > MAX_DIMENSION_PIXELS || dimensions[1] > MAX_DIMENSION_PIXELS) {
            throw BusinessException.badRequest("media.dimensions_too_large",
                "Image dimensions exceed the maximum of " + MAX_DIMENSION_PIXELS + " pixels per side");
        }
    }

    private boolean matchesSignature(String contentType, byte[] content) {
        return switch (contentType) {
            case "image/jpeg" -> startsWith(content, 0xFF, 0xD8, 0xFF);
            case "image/png"  -> startsWith(content, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "image/webp" -> startsWithAscii(content, 0, "RIFF") && startsWithAscii(content, 8, "WEBP");
            case "application/pdf" -> startsWithAscii(content, 0, "%PDF");
            case "video/mp4" -> startsWithAscii(content, 4, "ftyp");
            default -> true;
        };
    }

    private boolean startsWith(byte[] content, int... expected) {
        if (content.length < expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if ((content[i] & 0xFF) != expected[i]) return false;
        }
        return true;
    }

    private boolean startsWithAscii(byte[] content, int offset, String expected) {
        byte[] expectedBytes = expected.getBytes(StandardCharsets.US_ASCII);
        if (content.length < offset + expectedBytes.length) return false;
        for (int i = 0; i < expectedBytes.length; i++) {
            if (content[offset + i] != expectedBytes[i]) return false;
        }
        return true;
    }
}
