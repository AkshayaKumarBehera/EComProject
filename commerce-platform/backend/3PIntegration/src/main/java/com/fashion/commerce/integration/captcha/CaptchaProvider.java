package com.fashion.commerce.integration.captcha;

import java.util.Locale;

/**
 * The captcha services the platform can verify against.
 *
 * <p>All three use the same server-side contract — POST the secret and the
 * browser's token to a {@code siteverify} endpoint, read {@code success} — so
 * one adapter serves them and the provider is a configuration choice
 * ({@code commerce.captcha.provider}), not a code one. Each has its own
 * {@code external-apis.integrations} entry for its endpoint, so each gets its
 * own circuit breaker and its URL stays configurable.
 *
 * <p>Checkbox-style challenges only (reCAPTCHA v2, hCaptcha, Turnstile). reCAPTCHA
 * v3 returns a score rather than a pass/fail and needs a threshold decision
 * the platform has not made.
 */
public enum CaptchaProvider {

    RECAPTCHA("recaptcha"),
    HCAPTCHA("hcaptcha"),
    TURNSTILE("turnstile");

    private final String code;

    CaptchaProvider(String code) { this.code = code; }

    /** The value of {@code commerce.captcha.provider}, and what the storefront widget is told. */
    public String code() { return code; }

    /** The {@code external-apis.integrations} entry holding this provider's endpoint. */
    public String integration() { return "captcha-" + code; }

    /** @throws IllegalStateException for anything else — a typo must stop startup, not pick a default */
    public static CaptchaProvider from(String value) {
        String v = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        for (CaptchaProvider provider : values()) {
            if (provider.code.equals(v)) return provider;
        }
        throw new IllegalStateException("commerce.captcha.provider must be none, recaptcha, "
            + "hcaptcha or turnstile, not '" + value + "'");
    }
}
