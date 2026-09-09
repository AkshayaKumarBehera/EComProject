package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationService;
import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.shared.outbox.OutboxEventHandler;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Resizes an uploaded asset into every configured variant, driven by the
 * outbox rather than called inline from upload — a slow or failing resize
 * must never fail (or even delay) the upload request itself, and the event
 * is durable so generation completes eventually even if this handler is
 * broken at the moment of upload.
 *
 * <p>Idempotent by construction: {@link MediaAsset#putVariant} upserts by
 * variant name, so redelivery (the outbox's own at-least-once guarantee)
 * simply regenerates and overwrites rather than duplicating.
 *
 * <p>All actual entity reads/writes go through {@link MediaVariantPersistence}
 * — see that class's javadoc for why this handler cannot safely touch
 * {@code MediaAsset} directly.
 */
@Component
class MediaVariantGenerationHandler implements OutboxEventHandler {

    private static final Logger log = LoggerFactory.getLogger(MediaVariantGenerationHandler.class);

    /**
     * Not a config property: how many attempts this specific background job
     * gets before giving up is an operational implementation detail of the
     * outbox integration, not something an administrator tunes per deployment.
     */
    private static final int MAX_ATTEMPTS = 5;

    private final MediaVariantPersistence persistence;
    private final MediaConfigurationService configuration;
    private final StorageProviderRegistry storageProviders;
    private final MediaVariantService variants;
    private final ObjectMapper json;

    MediaVariantGenerationHandler(MediaVariantPersistence persistence, MediaConfigurationService configuration,
                                  StorageProviderRegistry storageProviders, MediaVariantService variants,
                                  ObjectMapper json) {
        this.persistence = persistence;
        this.configuration = configuration;
        this.storageProviders = storageProviders;
        this.variants = variants;
        this.json = json;
    }

    @Override
    public String eventType() { return "MediaVariantGenerationRequested"; }

    @Override
    public void handle(OutboxEvent event) {
        UUID mediaId = parseMediaId(event);
        Optional<MediaVariantPersistence.ForGeneration> subject = persistence.beginGeneration(mediaId);
        // Deleted or already gone between enqueue and processing — nothing to generate for.
        if (subject.isEmpty()) return;

        try {
            List<MediaVariantPersistence.GeneratedResult> results = generateEveryVariant(subject.get());
            persistence.applyResults(mediaId, results);
        } catch (RuntimeException e) {
            if (event.getAttempts() + 1 >= MAX_ATTEMPTS) {
                log.warn("Giving up on variant generation for media {} after {} attempts: {}",
                    mediaId, event.getAttempts() + 1, e.toString());
                persistence.markFailed(mediaId);
                return; // terminal — do not ask the outbox to retry again
            }
            throw e; // transient: let the outbox back off and retry
        }
    }

    private List<MediaVariantPersistence.GeneratedResult> generateEveryVariant(MediaVariantPersistence.ForGeneration subject) {
        MediaConfigurationView effective = configuration.effective();
        byte[] original = readOriginal(subject, effective);

        List<MediaVariantPersistence.GeneratedResult> results = new ArrayList<>();
        effective.variantSettings().forEach((variantName, dims) ->
            variants.generate(original, dims.width(), dims.height()).ifPresent(generated -> {
                String variantKey = variantKey(effective, subject.storageKey(), variantName);
                storageProviders.active().store(variantKey, generated.content(), subject.mimeType());
                results.add(new MediaVariantPersistence.GeneratedResult(
                    variantName, variantKey, generated.width(), generated.height()));
            }));
        // A format ImageIO cannot decode (WebP, SVG) simply yields no results
        // here — the asset still becomes READY and serves its original for
        // every variant name, per MediaAsset#rendering's fallback.
        return results;
    }

    /**
     * The original physically lives at {@code originalPath/storageKey} (see
     * {@code DefaultMediaAssetService.originalStorageKey}), not the bare
     * {@code storageKey} — this must stay consistent with that convention.
     */
    private byte[] readOriginal(MediaVariantPersistence.ForGeneration subject, MediaConfigurationView effective) {
        String originalKey = effective.originalPath() + "/" + subject.storageKey();
        try (InputStream in = storageProviders.forName(subject.storageProvider()).retrieve(originalKey)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read original media for variant generation", e);
        }
    }

    /**
     * Mirrors exactly what {@code DefaultMediaUrlResolver.resolveVariantUrl}
     * builds as a URL ({@code publicBase/configuredPath/storageKey}), minus
     * the public base — the file must physically live where the resolved URL
     * says it does. Uses the configured path segment (not the fixed variant
     * name) so a deployment that renames e.g. {@code thumbnailPath} to
     * something else keeps generating and resolving consistently from that
     * point forward; renaming it does not retroactively move files already
     * generated under the old segment, matching the spec's own "do not
     * automatically move existing files" rule — those older assets simply
     * keep resolving under whatever path was configured when they were made.
     */
    private String variantKey(MediaConfigurationView effective, String originalKey, String variantName) {
        String pathSegment = switch (variantName) {
            case "thumbnail" -> effective.thumbnailPath();
            case "small" -> effective.smallPath();
            case "medium" -> effective.mediumPath();
            case "large" -> effective.largePath();
            default -> variantName;
        };
        return pathSegment + "/" + originalKey;
    }

    private UUID parseMediaId(OutboxEvent event) {
        try {
            return UUID.fromString(json.readTree(event.getPayload()).path("mediaId").asText());
        } catch (IOException e) {
            throw new IllegalStateException("Unreadable MediaVariantGenerationRequested payload", e);
        }
    }
}
