package com.fashion.commerce.admin.web;

import com.fashion.commerce.user.api.CaptchaGuard;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Which captcha provider the deployment has, for the store Configuration tab.
 *
 * <p>The provider is chosen per deployment ({@code commerce.captcha.provider} in
 * {@code 3p-integration.yml}), not per store; the store only decides whether its
 * sign-ups require one. This lets the tab say which provider a ticked
 * "CAPTCHA check enabled" would use — or that there is none, in which case
 * registration at that store would be refused rather than left unprotected.
 *
 * <p>Read-only, and under {@code /stores/{storeId}} so it inherits the store
 * routes' security. Reveals the provider's name only, never a key.
 */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/captcha")
class StoreCaptchaController {

    private final CaptchaGuard captcha;

    StoreCaptchaController(CaptchaGuard captcha) { this.captcha = captcha; }

    @GetMapping
    CaptchaGuard.ProviderStatus status(@PathVariable UUID storeId) {
        return captcha.providerStatus();
    }
}
