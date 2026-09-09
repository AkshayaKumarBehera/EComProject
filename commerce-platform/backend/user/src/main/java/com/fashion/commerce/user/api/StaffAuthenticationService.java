package com.fashion.commerce.user.api;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface StaffAuthenticationService {

    /** Exchanges a password for a short-lived access token and a refresh token. */
    AuthTokens login(String email, String password);

    /** Rotates a staff refresh token, with the same replay detection as a shopper's. */
    AuthTokens refresh(String refreshToken);

    void logout(String refreshToken);

    StaffProfile profile(UUID staffUserId);

    /** Creates an operator. Restricted to ADMIN at the endpoint. */
    StaffProfile create(String email, String password, String firstName, String lastName,
                        Set<String> roles);

    void setRoles(UUID staffUserId, Set<String> roles);

    void suspend(UUID staffUserId);

    /** Every operator, for the back office's own staff-management screen. */
    List<StaffProfile> listAll();
}
