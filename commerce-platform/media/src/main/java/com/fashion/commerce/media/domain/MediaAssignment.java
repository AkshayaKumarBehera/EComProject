package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.TargetType;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.util.UUID;

/**
 * Attaches an asset to a product, category or brand — {@code target_id} is
 * polymorphic on {@code target_type} rather than a foreign key, since one
 * column cannot reference three different tables. Referential integrity for
 * the target itself is the caller's responsibility (the facade in {@code app}
 * resolves the product/category/brand code to an id before calling this
 * module, the same way {@code MerchandisingService} already does today).
 */
@Entity
@Table(name = "media_assignment")
public class MediaAssignment extends BaseEntity {

    @Column(name = "target_id", nullable = false) private UUID targetId;
    @Column(name = "target_type", nullable = false, length = 20) private String targetType;
    @Column(name = "variant_id") private UUID variantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false)
    private MediaAsset media;

    @Column(name = "usage", nullable = false, length = 20) private String usage = "GALLERY";
    @Column(name = "position", nullable = false) private int position;
    @Column(name = "is_primary", nullable = false) private boolean primary;

    protected MediaAssignment() {}

    public MediaAssignment(TargetType targetType, UUID targetId, UUID variantId, MediaAsset media,
                           String usage, int position) {
        this.targetType = targetType.name();
        this.targetId = targetId;
        this.variantId = variantId;
        this.media = media;
        this.usage = usage;
        this.position = position;
    }

    public UUID getTargetId() { return targetId; }
    public TargetType getTargetType() { return TargetType.valueOf(targetType); }
    public UUID getVariantId() { return variantId; }
    public MediaAsset getMedia() { return media; }
    public String getUsage() { return usage; }
    public int getPosition() { return position; }
    public boolean isPrimary() { return primary; }

    public void reposition(int position) { this.position = position; }
    public void markPrimary(boolean primary) { this.primary = primary; }
}
