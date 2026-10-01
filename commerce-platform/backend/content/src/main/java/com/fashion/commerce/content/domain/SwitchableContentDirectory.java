package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ContentUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Routes reads across independently enabled local and external sources.
 * A healthy "not published" answer falls through to the secondary source.
 * If the primary external source is down, published local content may serve as
 * an explicitly configured resilience fallback; otherwise the outage remains a
 * 503 and is never disguised as an empty page.
 */
final class SwitchableContentDirectory implements ContentDirectory {
    private static final Logger log = LoggerFactory.getLogger(SwitchableContentDirectory.class);
    private final ContentDirectory primary;
    private final ContentDirectory secondary;

    SwitchableContentDirectory(ContentDirectory local, ContentDirectory external, String precedence) {
        if (local == null && external == null) {
            throw new IllegalArgumentException("At least one CMS delivery source must be enabled");
        }
        boolean externalFirst = "external-first".equalsIgnoreCase(precedence);
        if (!externalFirst && !"local-first".equalsIgnoreCase(precedence)) {
            throw new IllegalArgumentException("commerce.content.delivery-precedence must be local-first or external-first");
        }
        primary = externalFirst ? first(external, local) : first(local, external);
        secondary = primary == local ? external : local;
    }

    @Override public ContentPage page(String slug, ContentScope scope) {
        try {
            ContentPage page = primary.page(slug, scope);
            if (page.published() || secondary == null) return page;
        } catch (ContentUnavailableException unavailable) {
            if (secondary == null) throw unavailable;
            ContentPage fallback = secondary.page(slug, scope);
            if (!fallback.published()) throw unavailable;
            log.warn("Serving secondary CMS content for '{}' because the primary source is unavailable", slug);
            return fallback;
        }
        return secondary.page(slug, scope);
    }

    private static ContentDirectory first(ContentDirectory preferred, ContentDirectory fallback) {
        return preferred == null ? fallback : preferred;
    }
}
