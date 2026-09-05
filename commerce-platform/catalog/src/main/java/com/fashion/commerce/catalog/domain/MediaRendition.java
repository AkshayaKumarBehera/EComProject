package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.util.UUID;

/** A pre-generated derivative: 'thumbnail', 'zoom', 'hero'. */
@Entity
@Table(name = "media_rendition")
public class MediaRendition {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false)
    private Media media;

    @Column(name = "format",      nullable = false, length = 40)  private String format;
    @Column(name = "storage_key", nullable = false, length = 500) private String storageKey;
    @Column(name = "width")  private Integer width;
    @Column(name = "height") private Integer height;

    protected MediaRendition() {}

    MediaRendition(Media media, String format, String storageKey, Integer width, Integer height) {
        this.media = media;
        this.format = format;
        this.storageKey = storageKey;
        this.width = width;
        this.height = height;
    }

    public UUID getId() { return id; }
    public String getFormat() { return format; }
    public String getStorageKey() { return storageKey; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
}
