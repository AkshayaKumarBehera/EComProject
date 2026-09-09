package com.fashion.commerce.user.api;

import java.util.UUID;

public interface AuthenticationService {

    /**
     * Sends a login OTP to a phone number.
     *
     * <p>Returns normally whether or not an account exists, so the endpoint
     * cannot be used to discover which numbers are registered.
     */
    void requestLoginOtp(String phone);

    AuthTokens loginWithOtp(String phone, String otp);

    /** Secondary path. Email plus password, for customers who have set one. */
    AuthTokens loginWithPassword(String email, String password);

    /** Exchanges a refresh token for a new pair, rotating it in the process. */
    AuthTokens refresh(String refreshToken);

    void logout(String refreshToken);

    /** Ends every session — used after a password change or from "sign out everywhere". */
    void logoutEverywhere(UUID customerId);
}
