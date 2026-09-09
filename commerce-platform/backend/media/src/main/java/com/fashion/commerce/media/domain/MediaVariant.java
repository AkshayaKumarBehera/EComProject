package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaStatus;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

/** A generated derivative of a {@link MediaAsset}: 'thumbnail', 'small', 'medium', 'large'. */
@Entity
@Table(name = "media_variant")
public class MediaVariant extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false)
    private MediaAsset media;

    @Column(name = "variant_name", nullable = false, length = 20) private String variantName;
    @Column(name = "storage_key", nullable = false, length = 500) private String storageKey;
    @Column(name = "width") private Integer width;
    @Column(name = "height") private Integer height;
    @Column(name = "status", nullable = false, length = 20) private String status = MediaStatus.READY.name();
    @Column(name = "generated_at") private java.time.Instant generatedAt;
    @Column(name = "retry_count", nullable = false) private int retryCount;

    protected MediaVariant() {}

    MediaVariant(MediaAsset media, String variantName, String storageKey, Integer width, Integer height) {
        this.media = media;
        this.variantName = variantName;
        this.storageKey = storageKey;
        this.width = width;
        this.height = height;
        this.generatedAt = java.time.Instant.now();
    }

    void overwrite(String storageKey, Integer width, Integer height) {
        this.storageKey = storageKey;
        this.width = width;
        this.height = height;
        this.status = MediaStatus.READY.name();
        this.generatedAt = java.time.Instant.now();
    }

    public void markFailed() { this.status = MediaStatus.FAILED.name(); this.retryCount++; }

    public MediaAsset getMedia() { return media; }
    public String getVariantName() { return variantName; }
    public String getStorageKey() { return storageKey; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public MediaStatus getStatus() { return MediaStatus.valueOf(status); }
    public java.time.Instant getGeneratedAt() { return generatedAt; }
    public int getRetryCount() { return retryCount; }
}
