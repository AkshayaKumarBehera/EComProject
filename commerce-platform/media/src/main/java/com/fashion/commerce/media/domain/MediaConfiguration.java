package com.fashion.commerce.media.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * The administrator-managed override layer, singleton by convention (one
 * logical row per deployment — {@link com.fashion.commerce.media.persistence.MediaConfigurationRepository}
 * always reads the single row, creating it on first access).
 *
 * <p>Every column is nullable: null means "no override, defer to {@code
 * media.*} application configuration". {@link BaseEntity#getRowVersion()} is
 * the optimistic lock two administrators editing at once collide on — see
 * {@code MediaConfigurationService.update}.
 */
@Entity
@Table(name = "media_configuration")
public class MediaConfiguration extends BaseEntity {

    @Column(name = "storage_provider", length = 20) private String storageProvider;
    @Column(name = "base_url", length = 500) private String baseUrl;
    @Column(name = "cdn_url", length = 500) private String cdnUrl;
    @Column(name = "public_base_url", length = 500) private String publicBaseUrl;
    @Column(name = "original_path", length = 100) private String originalPath;
    @Column(name = "thumbnail_path", length = 100) private String thumbnailPath;
    @Column(name = "small_path", length = 100) private String smallPath;
    @Column(name = "medium_path", length = 100) private String mediumPath;
    @Column(name = "large_path", length = 100) private String largePath;
    @Column(name = "max_file_size_bytes") private Long maxFileSizeBytes;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "allowed_mime_types")
    private List<String> allowedMimeTypes;

    // Where bytes actually live — deliberately still excludes any credential;
    // S3 auth stays on the AWS SDK's own default credential chain regardless
    // of what this row (or the Backoffice screen that edits it) holds.
    @Column(name = "local_root_directory", length = 500) private String localRootDirectory;
    @Column(name = "s3_bucket", length = 63) private String s3Bucket;
    @Column(name = "s3_region", length = 50) private String s3Region;
    @Column(name = "s3_endpoint_override", length = 500) private String s3EndpointOverride;

    @Column(name = "updated_by") private UUID updatedBy;

    // Eager rather than this codebase's usual lazy default: at most four rows,
    // always needed the moment this entity is touched at all (every read goes
    // through DefaultMediaConfigurationService.merge, which always inspects
    // it), and reading it lazily proved fragile in practice — self-invocation
    // between this service's own methods (effective() -> refresh() ->
    // merge(), or update() -> refresh()) silently bypasses Spring's
    // @Transactional proxy, so a lazy collection could be touched outside any
    // transaction depending on which method a caller happened to enter through.
    @OneToMany(mappedBy = "configuration", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<MediaVariantSetting> variantSettings = new ArrayList<>();

    protected MediaConfiguration() {}

    public String getStorageProvider() { return storageProvider; }
    public String getBaseUrl() { return baseUrl; }
    public String getCdnUrl() { return cdnUrl; }
    public String getPublicBaseUrl() { return publicBaseUrl; }
    public String getOriginalPath() { return originalPath; }
    public String getThumbnailPath() { return thumbnailPath; }
    public String getSmallPath() { return smallPath; }
    public String getMediumPath() { return mediumPath; }
    public String getLargePath() { return largePath; }
    public Long getMaxFileSizeBytes() { return maxFileSizeBytes; }
    public List<String> getAllowedMimeTypes() { return allowedMimeTypes; }
    public String getLocalRootDirectory() { return localRootDirectory; }
    public String getS3Bucket() { return s3Bucket; }
    public String getS3Region() { return s3Region; }
    public String getS3EndpointOverride() { return s3EndpointOverride; }
    public UUID getUpdatedBy() { return updatedBy; }
    public List<MediaVariantSetting> getVariantSettings() { return Collections.unmodifiableList(variantSettings); }

    public void setStorageProvider(String v) { storageProvider = v; }
    public void setBaseUrl(String v) { baseUrl = v; }
    public void setCdnUrl(String v) { cdnUrl = v; }
    public void setPublicBaseUrl(String v) { publicBaseUrl = v; }
    public void setOriginalPath(String v) { originalPath = v; }
    public void setThumbnailPath(String v) { thumbnailPath = v; }
    public void setSmallPath(String v) { smallPath = v; }
    public void setMediumPath(String v) { mediumPath = v; }
    public void setLargePath(String v) { largePath = v; }
    public void setMaxFileSizeBytes(Long v) { maxFileSizeBytes = v; }
    public void setAllowedMimeTypes(List<String> v) { allowedMimeTypes = v; }
    public void setLocalRootDirectory(String v) { localRootDirectory = v; }
    public void setS3Bucket(String v) { s3Bucket = v; }
    public void setS3Region(String v) { s3Region = v; }
    public void setS3EndpointOverride(String v) { s3EndpointOverride = v; }
    public void setUpdatedBy(UUID v) { updatedBy = v; }

    public void putVariantSetting(String variantName, int width, int height) {
        variantSettings.stream()
            .filter(s -> s.getVariantName().equals(variantName))
            .findFirst()
            .ifPresentOrElse(
                existing -> existing.resize(width, height),
                () -> variantSettings.add(new MediaVariantSetting(this, variantName, width, height)));
    }

    public void removeVariantSetting(String variantName) {
        variantSettings.removeIf(s -> s.getVariantName().equals(variantName));
    }
}
