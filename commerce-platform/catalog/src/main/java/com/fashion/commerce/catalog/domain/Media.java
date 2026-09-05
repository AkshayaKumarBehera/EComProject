package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

/** The master asset as uploaded. Renditions are derived from it, never the reverse. */
@Entity
@Table(name = "media")
public class Media {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "storage_key", nullable = false, length = 500) private String storageKey;
    @Column(name = "mime_type",   nullable = false, length = 80)  private String mimeType;
    @Column(name = "width")  private Integer width;
    @Column(name = "height") private Integer height;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    @OneToMany(mappedBy = "media", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MediaRendition> renditions = new ArrayList<>();

    protected Media() {}

    public Media(String storageKey, String mimeType, Integer width, Integer height) {
        this.storageKey = storageKey;
        this.mimeType = mimeType;
        this.width = width;
        this.height = height;
    }

    @PrePersist void stampCreated() { if (createdAt == null) createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getStorageKey() { return storageKey; }
    public String getMimeType() { return mimeType; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public List<MediaRendition> getRenditions() { return Collections.unmodifiableList(renditions); }

    public MediaRendition addRendition(String format, String key, Integer w, Integer h) {
        renditions.stream().filter(r -> r.getFormat().equals(format)).findFirst()
            .ifPresent(r -> { throw new IllegalStateException(
                "Rendition " + format + " already exists for media " + id); });
        MediaRendition r = new MediaRendition(this, format, key, w, h);
        renditions.add(r);
        return r;
    }

    /**
     * The requested rendition, falling back to the master asset.
     *
     * <p>Falling back rather than returning empty is deliberate: rendition
     * generation is asynchronous, so a product photographed minutes ago will not
     * have a thumbnail yet. Showing the full-size image briefly is a bandwidth
     * cost; showing a broken image is a lost sale.
     */
    public MediaAsset asset(String format) {
        return renditions.stream()
            .filter(r -> r.getFormat().equals(format))
            .findFirst()
            .map(r -> new MediaAsset(r.getStorageKey(), format, r.getWidth(), r.getHeight(), false))
            .orElseGet(() -> new MediaAsset(storageKey, format, width, height, true));
    }

    /** Internal carrier; the published view type lives in {@code catalog.api}. */
    public record MediaAsset(String storageKey, String format,
                             Integer width, Integer height, boolean fallback) {}
}
