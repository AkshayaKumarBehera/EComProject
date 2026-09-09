package com.fashion.commerce.admin;

import com.fashion.commerce.media.api.*;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Wraps {@code media.api} with the {@link StaffAudit} record every other
 * admin-facing facade in this package already writes — see
 * {@code PromotionOperationsService} for the same shape. Configuration
 * changes get a richer detail map (previous/new values, reason, request id,
 * IP) since that is the one media action with real blast radius; ordinary
 * asset actions record what every other CRUD action here does.
 */
@Service
public class MediaOperationsService {

    private final MediaAssetService media;
    private final MediaConfigurationService configuration;
    private final StaffAudit audit;

    public MediaOperationsService(MediaAssetService media, MediaConfigurationService configuration, StaffAudit audit) {
        this.media = media;
        this.configuration = configuration;
        this.audit = audit;
    }

    @Transactional
    public MediaAssetView upload(MediaAssetService.UploadCommand command) {
        MediaAssetView uploaded = media.upload(withUploader(command));
        audit.record("MEDIA_UPLOADED", "MEDIA", uploaded.id().toString(),
            Map.of("fileName", nullToEmpty(uploaded.fileName()), "mediaType", uploaded.mediaType().name()));
        return uploaded;
    }

    @Transactional
    public MediaAssetView updateMetadata(UUID mediaId, String altText, String title) {
        MediaAssetView updated = media.updateMetadata(mediaId, altText, title);
        audit.record("MEDIA_METADATA_UPDATED", "MEDIA", mediaId.toString(), Map.of());
        return updated;
    }

    @Transactional
    public MediaAssetView replace(UUID mediaId, MediaAssetService.ReplaceCommand command) {
        MediaAssetView replaced = media.replace(mediaId, command);
        audit.record("MEDIA_REPLACED", "MEDIA", mediaId.toString(),
            Map.of("fileName", nullToEmpty(replaced.fileName())));
        return replaced;
    }

    @Transactional
    public void delete(UUID mediaId) {
        media.delete(mediaId);
        audit.record("MEDIA_DELETED", "MEDIA", mediaId.toString(), Map.of());
    }

    @Transactional
    public UUID assign(UUID mediaId, TargetType targetType, UUID targetId, UUID variantId, String usage, Integer position) {
        UUID assignmentId = media.assign(mediaId, targetType, targetId, variantId, usage, position);
        audit.record("MEDIA_ASSIGNED", "MEDIA", mediaId.toString(),
            Map.of("targetType", targetType.name(), "targetId", targetId.toString()));
        return assignmentId;
    }

    @Transactional
    public void unassign(UUID assignmentId) {
        media.unassign(assignmentId);
        audit.record("MEDIA_UNASSIGNED", "MEDIA_ASSIGNMENT", assignmentId.toString(), Map.of());
    }

    @Transactional
    public void setPrimary(UUID assignmentId) {
        media.setPrimary(assignmentId);
        audit.record("MEDIA_PRIMARY_SET", "MEDIA_ASSIGNMENT", assignmentId.toString(), Map.of());
    }

    @Transactional
    public void reorder(TargetType targetType, UUID targetId, List<UUID> orderedAssignmentIds) {
        media.reorder(targetType, targetId, orderedAssignmentIds);
        audit.record("MEDIA_REORDERED", targetType.name(), targetId.toString(), Map.of());
    }

    /**
     * Every field an administrator's Settings-screen save actually changes
     * ends up here, before and after — the audit trail this method writes
     * to is what makes "who changed the CDN URL and when" answerable weeks
     * later, matching this codebase's existing price/promotion audit
     * entries in spirit.
     */
    @Transactional
    public MediaConfigurationView updateConfiguration(MediaConfigurationService.UpdateCommand command,
                                                       String requestId, String ipAddress) {
        MediaConfigurationView before = configuration.effective();
        MediaConfigurationView after = configuration.update(command);
        audit.record("MEDIA_CONFIGURATION_UPDATED", "MEDIA_CONFIGURATION", "singleton", Map.of(
            "reason", command.reason() == null ? "" : command.reason(),
            "requestId", requestId == null ? "" : requestId,
            "ipAddress", ipAddress == null ? "" : ipAddress,
            "previousVersion", before.version(),
            "newVersion", after.version(),
            "overriddenFieldsAfter", after.overriddenFields(),
            "result", "SUCCESS"));
        return after;
    }

    private MediaAssetService.UploadCommand withUploader(MediaAssetService.UploadCommand command) {
        UUID staffId = CurrentStaff.find().map(CurrentStaff.Principal::id).orElse(null);
        return new MediaAssetService.UploadCommand(command.originalFilename(), command.contentType(),
            command.content(), command.mediaType(), command.altText(), command.title(), staffId);
    }

    private String nullToEmpty(String value) { return value == null ? "" : value; }
}
