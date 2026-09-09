package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationView;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The effective configuration snapshot every read path (URL resolution,
 * upload validation) actually consults — never the repository directly, so
 * an in-flight upload never sees a half-applied administrator change.
 *
 * <p>Plain {@link AtomicReference}, no cache library: matches
 * {@code shared.ratelimit.RateLimitFilter}'s existing in-memory style, and a
 * single mutable reference is all a single-row, infrequently-written value
 * needs.
 */
@Component
class MediaConfigurationCache {

    private final AtomicReference<MediaConfigurationView> current = new AtomicReference<>();

    MediaConfigurationView get() { return current.get(); }

    void set(MediaConfigurationView view) { current.set(view); }
}
