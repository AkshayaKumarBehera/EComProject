package com.fashion.commerce.occ.web;

import com.fashion.commerce.user.api.OAuthTokenService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * The OAuth2 token endpoint, at the path an OCC client already expects.
 *
 * <p>Its existence is what makes securing the OCC surface possible at all:
 * requiring a token on an endpoint nobody can obtain a token for is an outage,
 * not a security control.
 *
 * <p>Parameters are read from the query string or a form body, whichever the
 * caller used. RFC 6749 specifies the form body, but SAP's own endpoint accepts
 * the query string and every integration written against it does the same —
 * insisting on the stricter reading would reject the call an existing client
 * already makes, which defeats the point of a compatibility surface.
 *
 * <p>POST only. GET is refused deliberately: a token in a URL is a token in a
 * proxy's cache, and a shared cache handing the next caller someone else's
 * bearer token is not a theoretical concern. Refusing the method is the one part
 * of the transport this endpoint will not bend on.
 */
@RestController
class OccTokenController {

    private final OAuthTokenService tokens;

    OccTokenController(OAuthTokenService tokens) { this.tokens = tokens; }

    @PostMapping("/authorizationserver/oauth/token")
    ResponseEntity<OAuthTokenService.OAuthTokens> token(
            @RequestParam("grant_type") String grantType,
            @RequestParam(name = "client_id", required = false) String clientId,
            @RequestParam(name = "client_secret", required = false) String clientSecret,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String password,
            @RequestParam(name = "refresh_token", required = false) String refreshToken) {

        OAuthTokenService.OAuthTokens issued =
            tokens.issue(grantType, clientId, clientSecret, username, password, refreshToken);

        // Required by RFC 6749 §5.1, and not a formality. Without no-store a
        // proxy or a browser may keep the response, and a bearer token served
        // from a cache to the next caller is a full account compromise.
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .body(issued);
    }
}
