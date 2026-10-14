package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import com.fashion.commerce.user.api.CaptchaGuard;
import com.fashion.commerce.user.api.CaptchaVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
class DefaultCaptchaGuard implements CaptchaGuard {

    private static final Logger log = LoggerFactory.getLogger(DefaultCaptchaGuard.class);

    /** Providers' tokens are a few KB at most; this keeps a junk body from being forwarded whole. */
    private static final int MAX_TOKEN_LENGTH = 4096;

    private final StoreDirectory stores;
    private final ObjectProvider<CaptchaVerifier> verifier;

    DefaultCaptchaGuard(StoreDirectory stores, ObjectProvider<CaptchaVerifier> verifier) {
        this.stores = stores;
        this.verifier = verifier;
    }

    @Override
    public Optional<Challenge> challengeFor(UUID storeId) {
        if (!required(storeId)) return Optional.empty();
        CaptchaVerifier configured = verifier.getIfAvailable();
        // Required but not configured: nothing to render. require() refuses the
        // request itself, with a message that says why.
        return configured == null ? Optional.empty()
            : Optional.of(new Challenge(configured.provider(), configured.siteKey()));
    }

    @Override
    public ProviderStatus providerStatus() {
        CaptchaVerifier configured = verifier.getIfAvailable();
        return configured == null ? new ProviderStatus(false, null)
            : new ProviderStatus(true, configured.provider());
    }

    @Override
    public void require(UUID storeId, String token) {
        if (!required(storeId)) return;

        CaptchaVerifier configured = verifier.getIfAvailable();
        if (configured == null) {
            // A deployment mistake, and worth being loud about: every
            // registration at this store is now refused until it is fixed.
            log.error("Store {} requires a captcha but no provider is configured "
                + "(commerce.captcha.provider); refusing the request", storeId);
            throw BusinessException.unavailable("captcha.not_configured",
                "Registration is temporarily unavailable.");
        }
        if (token == null || token.isBlank()) {
            throw BusinessException.badRequest("captcha.required",
                "Please complete the captcha to continue.");
        }
        if (token.length() > MAX_TOKEN_LENGTH) {
            throw BusinessException.badRequest("captcha.failed",
                "The captcha could not be verified. Please try again.");
        }

        switch (configured.verify(token)) {
            case PASSED -> { }
            case FAILED -> throw BusinessException.badRequest("captcha.failed",
                "The captcha could not be verified. Please try again.");
            case UNAVAILABLE -> throw BusinessException.unavailable("captcha.unavailable",
                "We could not verify the captcha right now. Please try again shortly.");
        }
    }

    private boolean required(UUID storeId) {
        return stores.checkoutFlags(storeId)
            .map(StoreDirectory.CheckoutFlags::captchaCheckEnabled).orElse(false);
    }
}
