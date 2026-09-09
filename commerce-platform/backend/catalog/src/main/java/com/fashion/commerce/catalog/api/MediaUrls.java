package com.fashion.commerce.catalog.api;

/**
 * Turns a stored object key into a URL a browser can fetch.
 *
 * <p>This exists because a {@code storage_key} is not a URL and the storefront
 * had no way to make one, which is why every tile rendered a grey placeholder
 * while the media tables sat there fully modelled. The key stays opaque in the
 * database — bucket, CDN host and path prefix are deployment concerns and must
 * not be baked into rows that outlive three CDN migrations.
 */
public interface MediaUrls {

    /** Absolute URL for an object key, or null when there is no key. */
    String urlFor(String storageKey);
}
