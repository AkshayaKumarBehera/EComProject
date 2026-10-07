package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationService;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Populates {@link MediaConfigurationCache} once at startup so the very
 * first request — an upload, a serve, a variant generation — sees an
 * administrator's persisted storage/URL overrides, not
 * {@link MediaProperties}'s bare defaults.
 *
 * <p>{@link DefaultMediaConfigurationService#effective()} deliberately has no
 * {@code @PostConstruct} warm-up of its own: self-invoking a
 * {@code @Transactional} method from inside that same bean's construction
 * bypasses Spring's proxy and would run outside any transaction. Calling it
 * from this separate bean instead is a genuine external, proxied call, so
 * the transaction — and therefore the lazy {@code variantSettings}
 * collection it touches — works exactly as it does for every other caller.
 * Without this, {@link LocalStorageProvider} and {@code S3StorageProvider} (3PIntegration)
 * (both of which read {@link MediaConfigurationCache} directly, never this
 * service, to avoid a circular dependency) would silently serve out of the
 * wrong location until some unrelated request happened to warm the cache
 * first.
 */
@Component
class MediaConfigurationWarmer {

    private final MediaConfigurationService configuration;

    MediaConfigurationWarmer(MediaConfigurationService configuration) {
        this.configuration = configuration;
    }

    @EventListener(ApplicationReadyEvent.class)
    void warm() {
        configuration.effective();
    }
}
