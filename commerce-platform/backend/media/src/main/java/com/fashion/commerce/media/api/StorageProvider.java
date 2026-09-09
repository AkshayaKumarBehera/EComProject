package com.fashion.commerce.media.api;

import java.io.InputStream;

/**
 * Actually moves bytes, behind whichever backend {@code media.storage.provider}
 * names. Business logic (upload validation, variant generation, assignment)
 * depends on this interface only — never on {@code LocalStorageProvider} or
 * {@code S3StorageProvider} directly, so the active implementation is a
 * configuration choice, not a code change.
 *
 * <p>A storage key is an opaque, server-generated path segment (see
 * {@code MediaValidationService.generateStorageKey}) — callers never supply
 * one, and a provider must never trust one it did not generate itself.
 */
public interface StorageProvider {

    /** Which {@code media.storage.provider} value selects this implementation. */
    String providerName();

    void store(String storageKey, byte[] content, String mimeType);

    InputStream retrieve(String storageKey);

    void delete(String storageKey);

    boolean exists(String storageKey);

    /**
     * A quick, side-effect-free probe used by the Media Settings "test
     * connection" action — must never throw, and must never surface a
     * credential or an internal path in its message.
     */
    ConnectivityResult testConnectivity();

    record ConnectivityResult(boolean healthy, String message) {}
}
