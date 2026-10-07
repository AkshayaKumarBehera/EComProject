package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.AuthTokens;
import org.springframework.stereotype.Component;

/**
 * Starts a staff session: an access token and a new refresh-token family.
 *
 * <p>Deliberately not on {@code StaffAuthenticationService}. "Issue a session
 * for this operator without a password" is the most sensitive thing this module
 * can do, so it lives where only this module's own sign-in paths — the password
 * check and the single-sign-on ticket exchange — can call it, rather than being
 * an interface method any other module could reach for.
 */
@Component
class StaffSessionIssuer {

    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;

    StaffSessionIssuer(AccessTokenIssuer accessTokens, RefreshTokenService refreshTokens) {
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
    }

    AuthTokens issue(StaffUser user) {
        return new AuthTokens(user.getId(),
            accessTokens.issueForStaff(user.getId(), user.getEmail(), user.getRoles()),
            accessTokens.validitySeconds(),
            refreshTokens.issueNewStaffFamily(user.getId()));
    }
}
