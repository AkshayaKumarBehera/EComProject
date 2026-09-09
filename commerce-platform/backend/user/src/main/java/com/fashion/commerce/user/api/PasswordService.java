package com.fashion.commerce.user.api;

import java.util.UUID;

public interface PasswordService {

    /**
     * Starts a password reset. Always returns normally, including for an unknown
     * or unverified address: a different response for a registered address turns
     * this endpoint into an account-existence oracle.
     */
    void requestReset(String email);

    /** Consumes the reset token, sets the password, and ends every existing session. */
    void resetPassword(String email, String token, String newPassword);

    void changePassword(UUID customerId, String currentPassword, String newPassword);
}
