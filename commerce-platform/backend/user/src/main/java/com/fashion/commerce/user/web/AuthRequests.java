package com.fashion.commerce.user.web;

import jakarta.validation.constraints.*;

/**
 * Request bodies for the auth endpoints.
 *
 * <p>Phone validation is Indian-specific: ten digits beginning 6-9. Rejecting
 * the obviously-wrong shape here saves an SMS charge on every typo, which at
 * volume is a real cost rather than a nicety.
 */
final class AuthRequests {

    private AuthRequests() {}

    private static final String PHONE = "^[6-9][0-9]{9}$";

    record OtpRequest(
        @NotBlank @Pattern(regexp = PHONE, message = "must be a 10-digit Indian mobile number")
        String phone) {}

    record OtpLogin(
        @NotBlank @Pattern(regexp = PHONE, message = "must be a 10-digit Indian mobile number")
        String phone,
        @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "must be a 6-digit code")
        String otp) {}

    record Register(
        @NotBlank @Pattern(regexp = PHONE, message = "must be a 10-digit Indian mobile number")
        String phone,
        @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "must be a 6-digit code")
        String otp,
        @NotBlank @Email String email,
        @NotBlank @Size(max = 80) String firstName,
        @Size(max = 80) String lastName) {}

    record PasswordLogin(
        @NotBlank @Email String email,
        @NotBlank String password) {}

    record RefreshRequest(@NotBlank String refreshToken) {}

    record ForgotPassword(@NotBlank @Email String email) {}

    record ResetPassword(
        @NotBlank @Email String email,
        @NotBlank String token,
        @NotBlank @Size(min = 8, max = 128) String newPassword) {}
}
