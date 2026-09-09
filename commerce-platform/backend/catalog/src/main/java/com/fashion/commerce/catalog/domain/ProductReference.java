package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * "Complete the look", "similar styles", "customers also bought".
 *
 * <p>Directional on purpose: recommending a dupatta from a kurta is not the same
 * editorial statement as recommending a kurta from a dupatta, so the reverse link
 * is created explicitly when it is wanted rather than implied.
 */
@Entity
@Table(name = "product_reference")
public class ProductReference {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "source_product_id", nullable = false) private UUID sourceProductId;
    @Column(name = "target_product_id", nullable = false) private UUID targetProductId;

    @Column(name = "reference_type", nullable = false, length = 30) private String referenceType;
    @Column(name = "position", nullable = false) private int position;
    @Column(name = "active",   nullable = false) private boolean active = true;

    protected ProductReference() {}

    public ProductReference(UUID sourceProductId, UUID targetProductId,
                            String referenceType, int position) {
        this.sourceProductId = sourceProductId;
        this.targetProductId = targetProductId;
        this.referenceType = referenceType;
        this.position = position;
    }

    public UUID getId() { return id; }
    public UUID getSourceProductId() { return sourceProductId; }
    public UUID getTargetProductId() { return targetProductId; }
    public String getReferenceType() { return referenceType; }
    public boolean isActive() { return active; }

    public void deactivate() { this.active = false; }
}
