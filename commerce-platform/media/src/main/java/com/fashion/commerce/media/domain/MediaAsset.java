package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaStatus;
import com.fashion.commerce.media.api.MediaType;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * The master asset as uploaded. Variants are derived from it, never the
 * reverse — see {@link MediaVariant}.
 *
 * <p>Status/type/provider are plain strings backed by a database CHECK
 * constraint rather than {@code @Enumerated}, matching every other status-like
 * column in this codebase (e.g. {@code Product.status}) — a new value is a
 * migration either way, so a Java enum buys type safety at the {@code api}
 * boundary without the schema paying for it twice.
 */
@Entity
@Table(name = "media_asset")
public class MediaAsset extends BaseEntity {

    @Column(name = "storage_key", nullable = false, length = 500) private String storageKey;
    @Column(name = "mime_type", nullable = false, length = 80) private String mimeType;
    @Column(name = "width") private Integer width;
    @Column(name = "height") private Integer height;
    @Column(name = "media_type", nullable = false, length = 30) private String mediaType;
    @Column(name = "file_name", length = 255) private String fileName;
    @Column(name = "alt_text", length = 500) private String altText;
    @Column(name = "title", length = 255) private String title;
    @Column(name = "uploaded_by") private UUID uploadedBy;
    @Column(name = "status", nullable = false, length = 20) private String status = MediaStatus.UPLOADED.name();
    @Column(name = "storage_provider", nullable = false, length = 20) private String storageProvider;
    @Column(name = "size_bytes") private Long sizeBytes;
    @Column(name = "checksum", length = 128) private String checksum;

    // Eager for the same reason MediaConfiguration.variantSettings is: at
    // most four rows, always needed whenever this entity is touched at all
    // (variant generation, URL resolution, gallery rendering all read it
    // immediately), and a lazy load proved fragile here specifically —
    // MediaVariantGenerationHandler is invoked through OutboxEventProcessor's
    // own self-invoked runHandlers() call, which silently bypasses Spring's
    // @Transactional proxy, so touching this collection there ran outside
    // any transaction regardless of which annotation was on which method.
    @OneToMany(mappedBy = "media", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<MediaVariant> variants = new ArrayList<>();

    protected MediaAsset() {}

    public MediaAsset(String storageKey, String mimeType, Integer width, Integer height,
                      MediaType mediaType, String fileName, String altText, String title,
                      UUID uploadedBy, String storageProvider, Long sizeBytes, String checksum) {
        this.storageKey = storageKey;
        this.mimeType = mimeType;
        this.width = width;
        this.height = height;
        this.mediaType = mediaType.name();
        this.fileName = fileName;
        this.altText = altText;
        this.title = title;
        this.uploadedBy = uploadedBy;
        this.storageProvider = storageProvider;
        this.sizeBytes = sizeBytes;
        this.checksum = checksum;
    }

    public String getStorageKey() { return storageKey; }
    public String getMimeType() { return mimeType; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public MediaType getMediaType() { return MediaType.valueOf(mediaType); }
    public String getFileName() { return fileName; }
    public String getAltText() { return altText; }
    public String getTitle() { return title; }
    public UUID getUploadedBy() { return uploadedBy; }
    public MediaStatus getStatus() { return MediaStatus.valueOf(status); }
    public String getStorageProvider() { return storageProvider; }
    public Long getSizeBytes() { return sizeBytes; }
    public String getChecksum() { return checksum; }
    public List<MediaVariant> getVariants() { return Collections.unmodifiableList(variants); }

    public void updateMetadata(String altText, String title) {
        this.altText = altText;
        this.title = title;
    }

    public void replaceContent(String storageKey, String mimeType, Integer width, Integer height,
                               Long sizeBytes, String checksum) {
        this.storageKey = storageKey;
        this.mimeType = mimeType;
        this.width = width;
        this.height = height;
        this.sizeBytes = sizeBytes;
        this.checksum = checksum;
        this.status = MediaStatus.UPLOADED.name();
        // Stale renditions of the old bytes must not keep serving under the
        // new asset's identity — regenerated fresh by the same outbox path a
        // first upload takes.
        variants.clear();
    }

    public void markProcessing() { this.status = MediaStatus.PROCESSING.name(); }
    public void markReady()      { this.status = MediaStatus.READY.name(); }
    public void markFailed()     { this.status = MediaStatus.FAILED.name(); }
    public void markDeleted()    { this.status = MediaStatus.DELETED.name(); }

    /**
     * Upsert by variant name — safe to call more than once for the same
     * variant, which is exactly what an at-least-once outbox retry does.
     */
    public MediaVariant putVariant(String variantName, String storageKey, Integer width, Integer height) {
        return variants.stream()
            .filter(v -> v.getVariantName().equals(variantName))
            .findFirst()
            .map(existing -> { existing.overwrite(storageKey, width, height); return existing; })
            .orElseGet(() -> {
                MediaVariant created = new MediaVariant(this, variantName, storageKey, width, height);
                variants.add(created);
                return created;
            });
    }

    /** The requested variant if generated, else the master asset — never a broken image while generation is in flight. */
    public MediaAssetRendering rendering(String variantName) {
        return variants.stream()
            .filter(v -> v.getVariantName().equals(variantName))
            .findFirst()
            .map(v -> new MediaAssetRendering(v.getStorageKey(), variantName, v.getWidth(), v.getHeight(), false))
            .orElseGet(() -> new MediaAssetRendering(storageKey, variantName, width, height, true));
    }

    /** Internal carrier; the published view lives in {@code media.api.MediaAssetView}. */
    public record MediaAssetRendering(String storageKey, String variantName,
                                      Integer width, Integer height, boolean fallback) {}
}
