package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Attaches an asset to a style, or to one variant of it.
 *
 * <p>{@code variantId == null} means style-level. In fashion the split is
 * meaningful: photography is shot per colour, not per size, so the navy kurta
 * has its own gallery while the size chart belongs to the style.
 */
@Entity
@Table(name = "product_media")
public class ProductMedia {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "product_id", nullable = false) private UUID productId;
    @Column(name = "variant_id")                   private UUID variantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false)
    private Media media;

    @Column(name = "usage", nullable = false, length = 20) private String usage = "GALLERY";
    @Column(name = "position", nullable = false)           private int position;

    protected ProductMedia() {}

    public ProductMedia(UUID productId, UUID variantId, Media media, String usage, int position) {
        this.productId = productId;
        this.variantId = variantId;
        this.media = media;
        this.usage = usage;
        this.position = position;
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public UUID getVariantId() { return variantId; }
    public Media getMedia() { return media; }
    public String getUsage() { return usage; }
    public int getPosition() { return position; }
}
