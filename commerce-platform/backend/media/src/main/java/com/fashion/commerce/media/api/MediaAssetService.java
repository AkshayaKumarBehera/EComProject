package com.fashion.commerce.media.api;

import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The Media Library's whole feature set: upload, search, replace, delete,
 * download, and assignment to a product/category/brand.
 *
 * <p>Every mutating method here is called from {@code app}'s
 * {@code MediaOperationsService}, which wraps it with a {@code StaffAudit}
 * record — this interface itself stays audit-agnostic, the same separation
 * every other admin-facing module service in this codebase already keeps.
 */
public interface MediaAssetService {

    record UploadCommand(String originalFilename, String contentType, byte[] content,
                         MediaType mediaType, String altText, String title, UUID uploadedBy) {}

    record ReplaceCommand(String originalFilename, String contentType, byte[] content) {}

    record SearchQuery(String query, MediaType mediaType, MediaStatus status,
                       UUID uploadedBy, Instant createdFrom, Instant createdTo,
                       int page, int size) {}

    record SearchResult(List<MediaAssetView> items, long totalCount) {}

    record Download(InputStream content, String fileName, String mimeType, long sizeBytes) {}

    MediaAssetView upload(UploadCommand command);

    SearchResult search(SearchQuery query);

    MediaAssetView get(UUID mediaId);

    MediaAssetView updateMetadata(UUID mediaId, String altText, String title);

    MediaAssetView replace(UUID mediaId, ReplaceCommand command);

    void delete(UUID mediaId);

    Download download(UUID mediaId);

    /**
     * @param variantId scopes the assignment to one product variant rather
     *        than the whole target (e.g. photography shot per colourway) —
     *        meaningful for {@code TargetType.PRODUCT} only, always null for
     *        category/brand assignments. See {@code MediaAssignmentView} for
     *        how a caller distinguishes a variant-scoped image from a
     *        style-level one.
     */
    UUID assign(UUID mediaId, TargetType targetType, UUID targetId, UUID variantId, String usage, Integer position);

    void unassign(UUID assignmentId);

    void setPrimary(UUID assignmentId);

    /** {@code orderedAssignmentIds} is the full gallery for this target, in the new order. */
    void reorder(TargetType targetType, UUID targetId, List<UUID> orderedAssignmentIds);

    List<MediaAssignmentView> assignmentsFor(TargetType targetType, UUID targetId);
}
