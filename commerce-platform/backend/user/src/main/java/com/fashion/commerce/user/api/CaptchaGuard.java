package com.fashion.commerce.user.api;

import java.util.Optional;
import java.util.UUID;

/**
 * The captcha rule for a store: required when the store's
 * {@code captchaCheckEnabled} flag (Backoffice → Base Store → Configuration) is
 * on, and then enforced — a request without a solved challenge is refused.
 *
 * <p>Fails closed. A store that asks for a captcha while the deployment has no
 * provider configured refuses the request (503) instead of waving it through,
 * and a provider that cannot be reached refuses it too: a captcha that opens
 * whenever its provider is down protects nothing, because bots are patient.
 */
public interface CaptchaGuard {

    /** What the storefront needs to render the widget; empty when this store requires none. */
    Optional<Challenge> challengeFor(UUID storeId);

    record Challenge(String provider, String siteKey) {}

    /**
     * Whether the deployment has a captcha provider at all, and which.
     *
     * <p>For the Backoffice, which needs to warn an operator that switching a
     * store's check on would refuse every registration. Not secret: the provider's
     * name is shown to every shopper on the sign-up form.
     */
    ProviderStatus providerStatus();

    /** {@code provider} is null when none is configured. */
    record ProviderStatus(boolean configured, String provider) {}

    /**
     * Does nothing when the store requires no captcha.
     *
     * @param token the solved challenge from the browser; may be null
     * @throws com.fashion.commerce.shared.error.BusinessException
     *         400 {@code captcha.required} with no token, 400 {@code captcha.failed}
     *         for a wrong one, 503 {@code captcha.unavailable} when the provider
     *         cannot be reached, 503 {@code captcha.not_configured} when the store
     *         requires one and the deployment has none
     */
    void require(UUID storeId, String token);
}
