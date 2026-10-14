package com.fashion.commerce.user.api;

/**
 * Checks a captcha solution with whichever provider the deployment uses
 * (reCAPTCHA, hCaptcha or Cloudflare Turnstile).
 *
 * <p>User owns the question — "did a human solve this?" — and nothing about
 * how it is answered. The provider, its keys and its HTTP call are the
 * 3PIntegration module's, selected by {@code commerce.captcha.provider} in
 * {@code 3p-integration.yml}. With no provider selected there is no bean at
 * all, which {@link CaptchaGuard} reads as "not configured".
 */
public interface CaptchaVerifier {

    /** {@code recaptcha}, {@code hcaptcha} or {@code turnstile}. */
    String provider();

    /** The public key the storefront widget is rendered with. Not a secret. */
    String siteKey();

    /**
     * Whether {@code token} is a solved challenge.
     *
     * <p>Never throws for a provider that cannot be reached: that is
     * {@link Outcome#UNAVAILABLE}, which is not the same as the token being
     * wrong and must never be treated as passing.
     */
    Outcome verify(String token);

    enum Outcome { PASSED, FAILED, UNAVAILABLE }
}
