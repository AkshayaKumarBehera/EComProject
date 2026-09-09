package com.fashion.commerce.media.api;

/**
 * Where an asset is in the upload-to-servable pipeline.
 *
 * <p>{@code UPLOADED} is the instant the bytes land in storage, before variant
 * generation has even been requested; {@code PROCESSING} covers the window an
 * outbox handler is actually resizing it. A master asset is servable at any
 * of these — {@link MediaAssetView#variantUrls()} falls back to the original
 * for a variant not yet generated, the same way the pre-refactor code did.
 */
public enum MediaStatus {
    UPLOADED, PROCESSING, READY, FAILED, DELETED
}
