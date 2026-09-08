package com.fashion.commerce.media.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

/** An administrator override of one variant's generated dimensions. */
@Entity
@Table(name = "media_variant_setting")
public class MediaVariantSetting extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "configuration_id", nullable = false)
    private MediaConfiguration configuration;

    @Column(name = "variant_name", nullable = false, length = 20) private String variantName;
    @Column(name = "width", nullable = false) private int width;
    @Column(name = "height", nullable = false) private int height;

    protected MediaVariantSetting() {}

    MediaVariantSetting(MediaConfiguration configuration, String variantName, int width, int height) {
        this.configuration = configuration;
        this.variantName = variantName;
        this.width = width;
        this.height = height;
    }

    void resize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public String getVariantName() { return variantName; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
}
