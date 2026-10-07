package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import com.fashion.commerce.user.api.CaptchaVerifier;
import com.fashion.commerce.user.api.CaptchaVerifier.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * The captcha rule: off unless the store asks for it, and then enforced —
 * failing closed whenever the check cannot be made.
 */
class DefaultCaptchaGuardTest {

    private final UUID store = UUID.randomUUID();
    private StoreDirectory stores;
    private ObjectProvider<CaptchaVerifier> provider;
    private CaptchaVerifier verifier;
    private DefaultCaptchaGuard guard;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        stores = mock(StoreDirectory.class);
        provider = mock(ObjectProvider.class);
        verifier = mock(CaptchaVerifier.class);
        when(verifier.provider()).thenReturn("turnstile");
        when(verifier.siteKey()).thenReturn("site-key");
        when(provider.getIfAvailable()).thenReturn(verifier);
        guard = new DefaultCaptchaGuard(stores, provider);
    }

    private void storeRequiresCaptcha(boolean required) {
        when(stores.checkoutFlags(store)).thenReturn(
            Optional.of(new StoreDirectory.CheckoutFlags(required, false)));
    }

    private static BusinessException refusal(Runnable action) {
        return catchThrowableOfType(action::run, BusinessException.class);
    }

    @Test
    @DisplayName("a store that does not ask for a captcha is never checked, token or not")
    void off_means_off() {
        storeRequiresCaptcha(false);

        assertThatCode(() -> guard.require(store, null)).doesNotThrowAnyException();
        verifyNoInteractions(verifier);
        assertThat(guard.challengeFor(store)).isEmpty();
    }

    @Test
    @DisplayName("a store the directory does not know is not asked for a captcha")
    void unknown_store() {
        when(stores.checkoutFlags(store)).thenReturn(Optional.empty());

        assertThatCode(() -> guard.require(store, null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a solved challenge passes")
    void passes() {
        storeRequiresCaptcha(true);
        when(verifier.verify("good")).thenReturn(Outcome.PASSED);

        assertThatCode(() -> guard.require(store, "good")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("no token is a 400, and the provider is not even asked")
    void token_required() {
        storeRequiresCaptcha(true);

        BusinessException e = refusal(() -> guard.require(store, null));
        assertThat(e.getCode()).isEqualTo("captcha.required");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(refusal(() -> guard.require(store, "  ")).getCode()).isEqualTo("captcha.required");
        verify(verifier, never()).verify(any());
    }

    @Test
    @DisplayName("a wrong token is a 400 the shopper can retry")
    void wrong_token() {
        storeRequiresCaptcha(true);
        when(verifier.verify("bad")).thenReturn(Outcome.FAILED);

        BusinessException e = refusal(() -> guard.require(store, "bad"));
        assertThat(e.getCode()).isEqualTo("captcha.failed");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("an oversized token is refused without being forwarded to the provider")
    void oversized_token() {
        storeRequiresCaptcha(true);

        assertThat(refusal(() -> guard.require(store, "x".repeat(5000))).getCode())
            .isEqualTo("captcha.failed");
        verify(verifier, never()).verify(any());
    }

    @Test
    @DisplayName("a provider outage is a 503 — the request is refused, not waved through")
    void outage_fails_closed() {
        storeRequiresCaptcha(true);
        when(verifier.verify("t")).thenReturn(Outcome.UNAVAILABLE);

        BusinessException e = refusal(() -> guard.require(store, "t"));
        assertThat(e.getCode()).isEqualTo("captcha.unavailable");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    @DisplayName("a store that asks for a captcha with no provider configured refuses, with or without a token")
    void required_but_not_configured_fails_closed() {
        storeRequiresCaptcha(true);
        when(provider.getIfAvailable()).thenReturn(null);

        BusinessException e = refusal(() -> guard.require(store, "anything"));
        assertThat(e.getCode()).isEqualTo("captcha.not_configured");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(refusal(() -> guard.require(store, null)).getCode()).isEqualTo("captcha.not_configured");
        // Nothing to render, so the storefront shows no widget.
        assertThat(guard.challengeFor(store)).isEmpty();
    }

    @Test
    @DisplayName("the storefront is told the provider and the public site key when a captcha is required")
    void challenge() {
        storeRequiresCaptcha(true);

        assertThat(guard.challengeFor(store)).hasValueSatisfying(c -> {
            assertThat(c.provider()).isEqualTo("turnstile");
            assertThat(c.siteKey()).isEqualTo("site-key");
        });
    }
}
