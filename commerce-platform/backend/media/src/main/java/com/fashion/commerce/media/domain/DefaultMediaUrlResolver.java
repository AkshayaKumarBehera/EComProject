package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaAssetRef;
import com.fashion.commerce.media.api.MediaConfigurationService;
import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.media.api.MediaUrlResolver;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds every media URL from the effective configuration — always through
 * {@link MediaConfigurationService#effective()}, never
 * {@link MediaConfigurationCache} directly, since that service is the only
 * thing that knows how to populate the cache the first time (via its own
 * correctly-transactional, externally-invoked call — see that service's own
 * javadoc on why a resolver reading the cache directly could see it still
 * empty, e.g. the very first URL this process ever resolves).
 */
@Component
class DefaultMediaUrlResolver implements MediaUrlResolver {

    private final MediaConfigurationService configuration;

    DefaultMediaUrlResolver(MediaConfigurationService configuration) { this.configuration = configuration; }

    @Override
    public String resolveOriginalUrl(MediaAssetRef asset) {
        MediaConfigurationView config = configuration.effective();
        return join(config.publicBaseUrl(), config.originalPath(), asset.storageKey());
    }

    @Override
    public String resolveVariantUrl(MediaAssetRef asset, String variant) {
        if ("original".equals(variant)) return resolveOriginalUrl(asset);

        MediaConfigurationView config = configuration.effective();
        String path = switch (variant) {
            case "thumbnail" -> config.thumbnailPath();
            case "small" -> config.smallPath();
            case "medium" -> config.mediumPath();
            case "large" -> config.largePath();
            default -> throw new IllegalArgumentException("Unsupported media variant: " + variant);
        };
        return join(config.publicBaseUrl(), path, asset.storageKey());
    }

    @Override
    public Map<String, String> resolveAllVariantUrls(MediaAssetRef asset) {
        Map<String, String> urls = new LinkedHashMap<>();
        urls.put("original", resolveOriginalUrl(asset));
        for (String variant : MediaValidationService.SUPPORTED_VARIANT_NAMES) {
            urls.put(variant, resolveVariantUrl(asset, variant));
        }
        return urls;
    }

    /** Joins URL segments with exactly one slash between them, never touching the {@code "://"} in {@code base}. */
    private String join(String base, String... segments) {
        StringBuilder result = new StringBuilder(stripTrailingSlash(base));
        for (String segment : segments) {
            String trimmed = stripTrailingSlash(stripLeadingSlash(segment));
            result.append('/').append(trimmed);
        }
        return result.toString();
    }

    private String stripLeadingSlash(String value) {
        return value.startsWith("/") ? value.substring(1) : value;
    }

    private String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
