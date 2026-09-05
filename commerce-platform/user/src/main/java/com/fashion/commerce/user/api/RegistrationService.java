package com.fashion.commerce.user.api;

import java.util.UUID;

public interface RegistrationService {

    /** Sends a registration OTP. Silent about whether the number is already registered. */
    void requestRegistrationOtp(String phone);

    /**
     * Completes registration and logs the customer straight in — an Indian
     * storefront that makes a newly registered customer log in again loses them.
     */
    AuthTokens register(String phone, String otp, String email,
                        String firstName, String lastName, UUID storeId);

    /**
     * Registration by email and password, as OCC's {@code UserSignUp} describes.
     *
     * <p>The sibling of the OTP flow above rather than a replacement for it. That
     * one proves a phone number and is what the Indian storefront uses; this one
     * proves nothing at sign-up, so the account starts with neither the phone nor
     * the email verified and cannot be used for a password reset until it is.
     */
    AuthTokens registerWithPassword(String login, String password, String firstName,
                                    String lastName, UUID storeId);
}
