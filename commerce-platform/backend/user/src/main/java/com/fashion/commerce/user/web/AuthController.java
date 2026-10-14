package com.fashion.commerce.user.web;

import com.fashion.commerce.user.api.*;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Unauthenticated endpoints: everything needed to obtain a token.
 *
 * <p>All of these return 202 or a token and never reveal whether an identifier
 * is registered — see the notes on the service interfaces. That is why, for
 * instance, requesting an OTP for an unknown number is a success.
 */
@RestController
@RequestMapping("/auth")
class AuthController {

    private final AuthenticationService auth;
    private final RegistrationService registration;
    private final PasswordService passwords;
    private final StoreDirectory stores;
    private final CaptchaGuard captcha;

    AuthController(AuthenticationService auth, RegistrationService registration,
                   PasswordService passwords, StoreDirectory stores, CaptchaGuard captcha) {
        this.auth = auth;
        this.registration = registration;
        this.passwords = passwords;
        this.stores = stores;
        this.captcha = captcha;
    }

    @PostMapping("/otp/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestLoginOtp(@Valid @RequestBody AuthRequests.OtpRequest request) {
        auth.requestLoginOtp(request.phone());
    }

    @PostMapping("/otp/verify")
    AuthTokens loginWithOtp(@Valid @RequestBody AuthRequests.OtpLogin request) {
        return auth.loginWithOtp(request.phone(), request.otp());
    }

    @PostMapping("/register/otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestRegistrationOtp(@Valid @RequestBody AuthRequests.RegistrationOtpRequest request) {
        // Before the OTP is issued: sending the SMS is the cost an automated
        // sign-up run inflicts, so that is what the captcha has to stand in front of.
        captcha.require(currentStoreId(), request.captchaToken());
        registration.requestRegistrationOtp(request.phone());
    }

    /** Public view of the captcha rule, for the sign-up page to render its widget. */
    record CaptchaView(boolean required, String provider, String siteKey) {}

    @GetMapping("/captcha")
    CaptchaView captcha() {
        return captcha.challengeFor(currentStoreId())
            .map(c -> new CaptchaView(true, c.provider(), c.siteKey()))
            .orElse(new CaptchaView(false, null, null));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    AuthTokens register(@Valid @RequestBody AuthRequests.Register request) {
        return registration.register(request.phone(), request.otp(), request.email(),
            request.firstName(), request.lastName(), currentStoreId());
    }

    @PostMapping("/login")
    AuthTokens login(@Valid @RequestBody AuthRequests.PasswordLogin request) {
        return auth.loginWithPassword(request.email(), request.password());
    }

    @PostMapping("/refresh")
    AuthTokens refresh(@Valid @RequestBody AuthRequests.RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody AuthRequests.RefreshRequest request) {
        auth.logout(request.refreshToken());
    }

    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgotPassword(@Valid @RequestBody AuthRequests.ForgotPassword request) {
        passwords.requestReset(request.email());
    }

    @PostMapping("/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody AuthRequests.ResetPassword request) {
        passwords.resetPassword(request.email(), request.token(), request.newPassword());
    }

    /** Registration records where the customer signed up, so the store must be resolvable. */
    private UUID currentStoreId() {
        StoreContext context = StoreContextHolder.require();
        return stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
    }
}
