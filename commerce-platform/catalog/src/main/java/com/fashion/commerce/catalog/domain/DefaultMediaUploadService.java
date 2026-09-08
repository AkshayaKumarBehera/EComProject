package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MediaUploadService;
import com.fashion.commerce.media.api.MediaAssetService;
import com.fashion.commerce.media.api.MediaType;
import org.springframework.stereotype.Service;

/**
 * Thin adapter over {@code media.api.MediaAssetService} — actual storage
 * (local disk, S3, validation, variant generation) now lives entirely in the
 * media module. Every upload through this path is tagged
 * {@link MediaType#PRODUCT_IMAGE}, matching what this endpoint has always
 * been used for; the Media Library's own upload screen (new in this
 * refactor) is how any other media type gets uploaded.
 */
@Service
class DefaultMediaUploadService implements MediaUploadService {

    private final MediaAssetService mediaAssets;

    DefaultMediaUploadService(MediaAssetService mediaAssets) { this.mediaAssets = mediaAssets; }

    @Override
    public UploadedMedia upload(String originalFilename, String contentType, byte[] content) {
        var uploaded = mediaAssets.upload(new MediaAssetService.UploadCommand(
            originalFilename, contentType, content, MediaType.PRODUCT_IMAGE, null, null, null));
        return new UploadedMedia(uploaded.id(), uploaded.variantUrls().get("original"));
    }
}
