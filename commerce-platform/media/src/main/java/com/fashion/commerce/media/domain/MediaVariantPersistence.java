package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaStatus;
import com.fashion.commerce.media.persistence.MediaAssetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The transactional boundary {@link MediaVariantGenerationHandler} actually
 * needs, on a bean of its own.
 *
 * <p>{@code OutboxEventProcessor.processOne} calls its own
 * {@code runHandlers} by plain unqualified method call — self-invocation,
 * which bypasses Spring's proxy entirely, so {@code runHandlers}'s own
 * {@code @Transactional(REQUIRES_NEW)} never actually applies to whatever a
 * handler does inside {@code handle()}. Every other handler in this codebase
 * happens not to need a transaction of its own (it either does nothing
 * transactional, or delegates immediately to an already-transactional
 * service on a different bean) — this is the first one that mutates JPA
 * entities directly, which surfaced the gap: {@code assets.findById(...)}
 * (itself independently transactional, via Spring Data's own repository
 * proxy) returns an entity that is detached the instant that call returns,
 * so any mutation after it is silently lost — no exception, dirty checking
 * simply never fires. Routing the actual read-mutate-save through a method
 * on this separate bean makes it a normal, correctly-proxied external call.
 */
@Service
class MediaVariantPersistence {

    record ForGeneration(String storageKey, String storageProvider, String mimeType) {}
    record GeneratedResult(String variantName, String storageKey, int width, int height) {}

    private final MediaAssetRepository assets;

    MediaVariantPersistence(MediaAssetRepository assets) { this.assets = assets; }

    @Transactional
    Optional<ForGeneration> beginGeneration(UUID mediaId) {
        return assets.findById(mediaId)
            .filter(asset -> asset.getStatus() != MediaStatus.DELETED)
            .map(asset -> {
                asset.markProcessing();
                return new ForGeneration(asset.getStorageKey(), asset.getStorageProvider(), asset.getMimeType());
            });
    }

    @Transactional
    void applyResults(UUID mediaId, List<GeneratedResult> results) {
        assets.findById(mediaId).ifPresent(asset -> {
            results.forEach(r -> asset.putVariant(r.variantName(), r.storageKey(), r.width(), r.height()));
            asset.markReady();
        });
    }

    @Transactional
    void markFailed(UUID mediaId) {
        assets.findById(mediaId).ifPresent(MediaAsset::markFailed);
    }
}
