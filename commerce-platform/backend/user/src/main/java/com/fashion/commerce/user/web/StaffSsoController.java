package com.fashion.commerce.user.web;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffSsoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Duration;
import java.util.List;

/**
 * Staff sign-in through an external identity provider, alongside the password
 * sign-in at {@code /staff/auth/login}, which this does not touch.
 *
 * <p>The two browser endpoints are plain redirects, not JSON: the provider sends
 * the person's browser here, and the Backoffice sends it onward. Under
 * {@code /staff/auth/**} so they are open to an unauthenticated browser — they
 * are the way in. What protects them is in {@link StaffSsoService}: a state that
 * works once, a cookie tying the attempt to the browser that began it, and an
 * operator that has to exist already.
 */
@RestController
@RequestMapping("/staff/auth/sso")
class StaffSsoController {

    /** Scoped to these routes, so no other request carries it. */
    static final String BINDING_COOKIE = "kala_sso";
    private static final String COOKIE_PATH = "/staff/auth/sso";

    private final StaffSsoService sso;

    StaffSsoController(StaffSsoService sso) { this.sso = sso; }

    /** Which sign-in buttons to show. Empty when no provider is switched on. */
    @GetMapping("/providers")
    List<StaffSsoService.ProviderInfo> providers() {
        return sso.providers();
    }

    /** Sends the browser to the provider, remembering which browser it was. */
    @GetMapping("/{provider}/start")
    ResponseEntity<Void> start(@PathVariable String provider) {
        StaffSsoService.Started started = sso.begin(provider);
        if (started.error() != null) return redirect(sso.landing(started.error()), null);

        ResponseCookie binding = ResponseCookie.from(BINDING_COOKIE, started.browserBinding())
            // Not readable by script; not sent on cross-site requests, except the
            // top-level navigation the provider's redirect back is (Lax); and
            // Secure wherever the platform is on https.
            .httpOnly(true).secure(sso.useSecureCookie()).sameSite("Lax")
            .path(COOKIE_PATH).maxAge(Duration.ofMinutes(10)).build();
        return redirect(started.redirect(), binding);
    }

    /**
     * Where the provider sends the person back. Always answers with a redirect
     * into the Backoffice — a ticket when it worked, a reason when it did not —
     * because the person is looking at a browser tab, not an API client.
     */
    @GetMapping("/{provider}/callback")
    ResponseEntity<Void> callback(@PathVariable String provider,
                                  @RequestParam(required = false) String code,
                                  @RequestParam(required = false) String state,
                                  @RequestParam(required = false) String error,
                                  @CookieValue(name = BINDING_COOKIE, required = false) String binding) {
        StaffSsoService.Completed result = sso.complete(provider, code, state, binding, error);

        // Spent either way: a retry starts a new attempt with a new cookie.
        ResponseCookie clear = ResponseCookie.from(BINDING_COOKIE, "")
            .httpOnly(true).secure(sso.useSecureCookie()).sameSite("Lax")
            .path(COOKIE_PATH).maxAge(Duration.ZERO).build();
        return redirect(sso.landing(result), clear);
    }

    record ExchangeRequest(@NotBlank @Size(max = 128) String ticket) {}

    /**
     * Trades the one-time ticket for a session — the same shape a password
     * sign-in returns. A POST, so the tokens travel in a body and never a URL.
     */
    @PostMapping("/exchange")
    AuthTokens exchange(@Valid @RequestBody ExchangeRequest request) {
        return sso.exchange(request.ticket());
    }

    private static ResponseEntity<Void> redirect(URI to, ResponseCookie cookie) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.FOUND)
            .header(HttpHeaders.LOCATION, to.toString())
            // The URL carries a code, a state or a ticket: none of it may be cached or replayed from history.
            .header(HttpHeaders.CACHE_CONTROL, "no-store");
        if (cookie != null) response.header(HttpHeaders.SET_COOKIE, cookie.toString());
        return response.build();
    }
}
