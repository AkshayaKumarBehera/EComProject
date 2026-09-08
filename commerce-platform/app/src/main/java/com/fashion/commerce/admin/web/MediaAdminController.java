package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MediaOperationsService;
import com.fashion.commerce.media.api.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The Media Library: upload, search, replace, delete, download, and
 * assignment to a product/category/brand. Storage-provider and
 * variant-generation logic live entirely in the {@code media} module —
 * this controller only translates HTTP to {@link MediaOperationsService}
 * calls, the same separation {@code CatalogAdminController} keeps.
 */
@RestController
@RequestMapping("/admin/v1/media")
class MediaAdminController {

    private final MediaOperationsService operations;
    private final MediaAssetService reads;

    MediaAdminController(MediaOperationsService operations, MediaAssetService reads) {
        this.operations = operations;
        this.reads = reads;
    }

    // ------------------------------------------------------------- library

    @GetMapping
    MediaAssetService.SearchResult search(@RequestParam(required = false) String query,
                                          @RequestParam(required = false) MediaType mediaType,
                                          @RequestParam(required = false) MediaStatus status,
                                          @RequestParam(required = false) UUID uploadedBy,
                                          @RequestParam(required = false) Instant createdFrom,
                                          @RequestParam(required = false) Instant createdTo,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "50") int size) {
        return reads.search(new MediaAssetService.SearchQuery(
            query, mediaType, status, uploadedBy, createdFrom, createdTo, page, size));
    }

    @PostMapping(consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    MediaAssetView upload(@RequestParam("file") MultipartFile file,
                         @RequestParam MediaType mediaType,
                         @RequestParam(required = false) String altText,
                         @RequestParam(required = false) String title) throws IOException {
        return operations.upload(new MediaAssetService.UploadCommand(
            file.getOriginalFilename(), file.getContentType(), file.getBytes(), mediaType, altText, title, null));
    }

    @GetMapping("/{id}")
    MediaAssetView get(@PathVariable UUID id) {
        return reads.get(id);
    }

    record MetadataRequest(String altText, String title) {}

    @PutMapping("/{id}")
    MediaAssetView updateMetadata(@PathVariable UUID id, @RequestBody MetadataRequest request) {
        return operations.updateMetadata(id, request.altText(), request.title());
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable UUID id) {
        operations.delete(id);
    }

    @PostMapping(value = "/{id}/replace", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    MediaAssetView replace(@PathVariable UUID id, @RequestParam("file") MultipartFile file) throws IOException {
        return operations.replace(id, new MediaAssetService.ReplaceCommand(
            file.getOriginalFilename(), file.getContentType(), file.getBytes()));
    }

    @GetMapping("/{id}/download")
    ResponseEntity<InputStreamResource> download(@PathVariable UUID id) {
        MediaAssetService.Download download = reads.download(id);
        return ResponseEntity.ok()
            .contentType(org.springframework.http.MediaType.parseMediaType(download.mimeType()))
            .contentLength(download.sizeBytes())
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(download.fileName()).build().toString())
            .body(new InputStreamResource(download.content()));
    }

    // --------------------------------------------------------- assignment

    record AssignRequest(@NotNull TargetType targetType, @NotNull UUID targetId,
                         UUID variantId, String usage, Integer position) {}

    @PostMapping("/{id}/assign")
    java.util.Map<String, UUID> assign(@PathVariable UUID id, @Valid @RequestBody AssignRequest request) {
        UUID assignmentId = operations.assign(id, request.targetType(), request.targetId(),
            request.variantId(), request.usage(), request.position());
        return java.util.Map.of("assignmentId", assignmentId);
    }

    @GetMapping("/assignments")
    List<MediaAssignmentView> assignmentsFor(@RequestParam TargetType targetType, @RequestParam UUID targetId) {
        return reads.assignmentsFor(targetType, targetId);
    }

    @PostMapping("/assignments/{assignmentId}/unassign")
    void unassign(@PathVariable UUID assignmentId) {
        operations.unassign(assignmentId);
    }

    @PostMapping("/assignments/{assignmentId}/primary")
    void setPrimary(@PathVariable UUID assignmentId) {
        operations.setPrimary(assignmentId);
    }

    record ReorderRequest(@NotNull TargetType targetType, @NotNull UUID targetId,
                          @NotNull List<UUID> orderedAssignmentIds) {}

    @PostMapping("/reorder")
    void reorder(@Valid @RequestBody ReorderRequest request) {
        operations.reorder(request.targetType(), request.targetId(), request.orderedAssignmentIds());
    }
}
