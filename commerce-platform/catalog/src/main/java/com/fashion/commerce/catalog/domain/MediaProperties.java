package com.fashion.commerce.catalog.domain;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where media is served from.
 *
 * <p>{@code baseUrl} is a CDN origin in production and a local path in
 * development, which is the whole reason it is configuration: the same rows
 * have to render in both without being rewritten.
 */
@ConfigurationProperties(prefix = "commerce.media")
public record MediaProperties(String baseUrl, String localDirectory) {

    public MediaProperties {
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "/media" : stripTrailingSlash(baseUrl);
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
