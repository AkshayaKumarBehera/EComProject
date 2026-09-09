package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.*;
import com.fashion.commerce.media.persistence.MediaAssetRepository;
import com.fashion.commerce.media.persistence.MediaAssignmentRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.UUID;

@Service
class DefaultMediaAssetService implements MediaAssetService {

    private final MediaAssetRepository assets;
    private final MediaAssignmentRepository assignments;
    private final MediaConfigurationService configuration;
    private final MediaValidationService validation;
    private final StorageProviderRegistry storageProviders;
    private final MediaUrlResolver urlResolver;
    private final OutboxWriter outbox;

    DefaultMediaAssetService(MediaAssetRepository assets, MediaAssignmentRepository assignments,
                             MediaConfigurationService configuration, MediaValidationService validation,
                             StorageProviderRegistry storageProviders, MediaUrlResolver urlResolver,
                             OutboxWriter outbox) {
        this.assets = assets;
        this.assignments = assignments;
        this.configuration = configuration;
        this.validation = validation;
        this.storageProviders = storageProviders;
        this.urlResolver = urlResolver;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public MediaAssetView upload(UploadCommand command) {
        MediaConfigurationView effective = configuration.effective();
        validation.validateUpload(command.contentType(), command.content(),
            effective.maxFileSizeBytes(), effective.allowedMimeTypes());

        String sanitizedFileName = validation.sanitizeFileName(command.originalFilename());
        String storageKey = validation.generateStorageKey(command.mediaType().name(), sanitizedFileName);
        int[] dimensions = validation.readDimensions(command.content());

        storageProviders.active().store(originalStorageKey(effective, storageKey), command.content(), command.contentType());

        MediaAsset asset = new MediaAsset(storageKey, command.contentType(),
            dimensions[0] < 0 ? null : dimensions[0], dimensions[1] < 0 ? null : dimensions[1],
            command.mediaType(), sanitizedFileName, command.altText(), command.title(),
            command.uploadedBy(), effective.storageProvider(),
            (long) command.content().length, checksum(command.content()));
        assets.save(asset);

        requestVariantGenerationIfImage(asset);
        return toView(asset);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchResult search(SearchQuery query) {
        Specification<MediaAsset> spec = buildSpecification(query);
        var page = assets.findAll(spec, PageRequest.of(query.page(), query.size()));
        return new SearchResult(page.getContent().stream().map(this::toView).toList(), page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public MediaAssetView get(UUID mediaId) {
        return toView(requireAsset(mediaId));
    }

    @Override
    @Transactional
    public MediaAssetView updateMetadata(UUID mediaId, String altText, String title) {
        MediaAsset asset = requireAsset(mediaId);
        asset.updateMetadata(altText, title);
        return toView(asset);
    }

    @Override
    @Transactional
    public MediaAssetView replace(UUID mediaId, ReplaceCommand command) {
        MediaAsset asset = requireAsset(mediaId);
        MediaConfigurationView effective = configuration.effective();
        validation.validateUpload(command.contentType(), command.content(),
            effective.maxFileSizeBytes(), effective.allowedMimeTypes());

        deleteStoredBytes(asset, effective);

        String sanitizedFileName = validation.sanitizeFileName(command.originalFilename());
        String storageKey = validation.generateStorageKey(asset.getMediaType().name(), sanitizedFileName);
        int[] dimensions = validation.readDimensions(command.content());
        storageProviders.active().store(originalStorageKey(effective, storageKey), command.content(), command.contentType());

        asset.replaceContent(storageKey, command.contentType(),
            dimensions[0] < 0 ? null : dimensions[0], dimensions[1] < 0 ? null : dimensions[1],
            (long) command.content().length, checksum(command.content()));

        requestVariantGenerationIfImage(asset);
        return toView(asset);
    }

    @Override
    @Transactional
    public void delete(UUID mediaId) {
        MediaAsset asset = requireAsset(mediaId);
        deleteStoredBytes(asset, configuration.effective());
        assignments.deleteAll(assignments.findByMedia_Id(mediaId));
        asset.markDeleted();
    }

    @Override
    @Transactional(readOnly = true)
    public Download download(UUID mediaId) {
        MediaAsset asset = requireAsset(mediaId);
        MediaConfigurationView effective = configuration.effective();
        var content = storageProviders.forName(asset.getStorageProvider())
            .retrieve(originalStorageKey(effective, asset.getStorageKey()));
        return new Download(content, asset.getFileName(), asset.getMimeType(),
            asset.getSizeBytes() == null ? 0 : asset.getSizeBytes());
    }

    @Override
    @Transactional
    public UUID assign(UUID mediaId, TargetType targetType, UUID targetId, UUID variantId, String usage, Integer position) {
        MediaAsset asset = requireAsset(mediaId);
        int resolvedPosition = position != null ? position
            : assignments.findByTargetTypeAndTargetIdOrderByPositionAsc(targetType.name(), targetId).size();
        MediaAssignment assignment = new MediaAssignment(targetType, targetId, variantId, asset,
            usage == null ? "GALLERY" : usage, resolvedPosition);
        return assignments.save(assignment).getId();
    }

    @Override
    @Transactional
    public void unassign(UUID assignmentId) {
        assignments.deleteById(assignmentId);
    }

    @Override
    @Transactional
    public void setPrimary(UUID assignmentId) {
        MediaAssignment target = assignments.findById(assignmentId)
            .orElseThrow(() -> BusinessException.notFound("MediaAssignment", assignmentId));
        assignments.findByTargetTypeAndTargetIdOrderByPositionAsc(
                target.getTargetType().name(), target.getTargetId())
            .forEach(a -> a.markPrimary(a.getId().equals(assignmentId)));
    }

    @Override
    @Transactional
    public void reorder(TargetType targetType, UUID targetId, List<UUID> orderedAssignmentIds) {
        var current = assignments.findByTargetTypeAndTargetIdOrderByPositionAsc(targetType.name(), targetId)
            .stream().collect(java.util.stream.Collectors.toMap(MediaAssignment::getId, a -> a));
        for (int i = 0; i < orderedAssignmentIds.size(); i++) {
            MediaAssignment assignment = current.get(orderedAssignmentIds.get(i));
            if (assignment != null) assignment.reposition(i);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<MediaAssignmentView> assignmentsFor(TargetType targetType, UUID targetId) {
        return assignments.findByTargetTypeAndTargetIdOrderByPositionAsc(targetType.name(), targetId).stream()
            .map(a -> new MediaAssignmentView(a.getId(), toView(a.getMedia()), a.getTargetType(),
                a.getTargetId(), a.getVariantId(), a.getUsage(), a.getPosition(), a.isPrimary()))
            .toList();
    }

    private void requestVariantGenerationIfImage(MediaAsset asset) {
        if (!asset.getMimeType().startsWith("image/")) {
            // Nothing to resize — the master asset is the only rendering any variant falls back to anyway.
            asset.markReady();
            return;
        }
        outbox.publish("MediaAsset", asset.getId(), "MediaVariantGenerationRequested",
            new MediaVariantGenerationRequested(asset.getId()));
    }

    private void deleteStoredBytes(MediaAsset asset, MediaConfigurationView effective) {
        StorageProvider provider = storageProviders.forName(asset.getStorageProvider());
        provider.delete(originalStorageKey(effective, asset.getStorageKey()));
        // A variant's own storage key is already the full physical path (see
        // MediaVariantGenerationHandler.variantKey) — unlike the original, it
        // needs no prefix computed here.
        asset.getVariants().forEach(v -> provider.delete(v.getStorageKey()));
    }

    /**
     * {@code MediaAsset.storageKey} is an opaque base identity, never itself
     * a real storage path — {@code MediaUrlResolver.resolveOriginalUrl}
     * builds the original's URL as {@code publicBase/originalPath/storageKey},
     * so the file must physically live at exactly {@code originalPath/storageKey}
     * for that URL to resolve, the same rule
     * {@code MediaVariantGenerationHandler.variantKey} already applies to
     * every generated variant.
     */
    private String originalStorageKey(MediaConfigurationView effective, String baseKey) {
        return effective.originalPath() + "/" + baseKey;
    }

    private MediaAsset requireAsset(UUID mediaId) {
        return assets.findById(mediaId).orElseThrow(() -> BusinessException.notFound("Media", mediaId));
    }

    private MediaAssetView toView(MediaAsset asset) {
        var ref = new MediaAssetRef(asset.getStorageKey(), asset.getFileName());

        // MediaUrlResolver only knows how to build a URL from a configured path
        // template — it has no idea whether a given variant was ever actually
        // generated. Existence lives here, on the loaded entity's own variants,
        // which is exactly why a variant not yet generated (or one whose source
        // format can't be resized at all, e.g. WebP/SVG) falls back to the
        // original's URL rather than a URL for a file that was never written.
        java.util.Map<String, String> variantUrls = new java.util.LinkedHashMap<>();
        java.util.Map<String, MediaAssetView.VariantDimensions> variantDimensions = new java.util.LinkedHashMap<>();
        String originalUrl = urlResolver.resolveOriginalUrl(ref);
        variantUrls.put("original", originalUrl);
        for (String variantName : MediaValidationService.SUPPORTED_VARIANT_NAMES) {
            asset.getVariants().stream()
                .filter(v -> v.getVariantName().equals(variantName) && v.getStatus() == MediaStatus.READY)
                .findFirst()
                .ifPresentOrElse(
                    v -> {
                        variantUrls.put(variantName, urlResolver.resolveVariantUrl(ref, variantName));
                        variantDimensions.put(variantName,
                            new MediaAssetView.VariantDimensions(v.getWidth(), v.getHeight()));
                    },
                    () -> variantUrls.put(variantName, originalUrl));
        }

        return new MediaAssetView(asset.getId(), asset.getFileName(), asset.getMimeType(), asset.getMediaType(),
            asset.getStatus(), asset.getWidth(), asset.getHeight(), asset.getSizeBytes(), asset.getAltText(),
            asset.getTitle(), asset.getUploadedBy(), asset.getCreatedAt(), asset.getStorageProvider(),
            variantUrls, variantDimensions);
    }

    private Specification<MediaAsset> buildSpecification(SearchQuery query) {
        return (root, criteriaQuery, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (query.mediaType() != null) predicates.add(cb.equal(root.get("mediaType"), query.mediaType().name()));
            if (query.status() != null) predicates.add(cb.equal(root.get("status"), query.status().name()));
            if (query.uploadedBy() != null) predicates.add(cb.equal(root.get("uploadedBy"), query.uploadedBy()));
            if (query.createdFrom() != null) predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), query.createdFrom()));
            if (query.createdTo() != null) predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), query.createdTo()));
            if (query.query() != null && !query.query().isBlank()) {
                String like = "%" + query.query().toLowerCase(java.util.Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("fileName")), like),
                    cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(root.get("altText")), like)));
            }
            // A soft-deleted asset never appears in the library unless the caller
            // explicitly asked for DELETED ones (an audit/recovery view).
            if (query.status() == null) predicates.add(cb.notEqual(root.get("status"), MediaStatus.DELETED.name()));
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private String checksum(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content);
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
