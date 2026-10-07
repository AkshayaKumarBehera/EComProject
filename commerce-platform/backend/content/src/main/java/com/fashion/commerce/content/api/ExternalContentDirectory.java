package com.fashion.commerce.content.api;

/**
 * A {@link ContentDirectory} served by an external headless CMS.
 *
 * <p>Implemented in the 3PIntegration module, which owns the HTTP call, the
 * endpoint and the resilience policy. Content decides whether to use it
 * ({@code commerce.content.external-pull-enabled}) and how it combines with
 * locally authored content; it never learns how the CMS is reached.
 */
public interface ExternalContentDirectory extends ContentDirectory {}
