package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * Actually stores a file, unlike {@link MediaService#register}, which only
 * ever recorded a storage key someone had already put there by some other
 * means. Before this there was no route by which a file an operator picked
 * on their own machine ever became a servable URL.
 */
public interface MediaUploadService {

    record UploadedMedia(UUID mediaId, String url) {}

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException (SERVICE_UNAVAILABLE) if no
     *         storage directory is configured — see {@code commerce.media.local-directory}
     */
    UploadedMedia upload(String originalFilename, String contentType, byte[] content);
}
