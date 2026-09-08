package com.fashion.commerce.media.api;

/**
 * The minimum a resolver needs to build a URL — never the full entity.
 *
 * <p>The spec this module implements sketches {@code MediaUrlResolver}
 * methods taking a {@code MediaAsset} directly, but the actual JPA entity
 * lives in {@code media.domain} and must stay there per this codebase's own
 * module-boundary rule (other modules depend on a module's {@code api}
 * package only, never its {@code domain}/{@code persistence}/{@code web}).
 * This record is the {@code api}-safe stand-in: everything URL resolution
 * needs and nothing a caller could use to reach into persistence.
 */
public record MediaAssetRef(String storageKey, String fileName) {}
