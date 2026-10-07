package com.fashion.commerce.integration.identity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.user.api.OidcFailure;
import com.fashion.commerce.user.api.OidcFailure.Kind;
import com.fashion.commerce.user.api.OidcProvider;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;

/**
 * {@link OidcProvider} for any standards-compliant OpenID Connect provider —
 * Okta today; Auth0, Google and Azure AD speak the same protocol and need only
 * their own settings.
 *
 * <p>The authorization-code flow with PKCE, and the ID token verified here
 * rather than trusted to a library default:
 *
 * <ul>
 *   <li><b>RS256 only.</b> The algorithm in a token's header is the attacker's to
 *       choose, so it is never taken as an instruction: {@code none} and the
 *       HMAC family (the classic "sign it with the public key" forgery) are
 *       refused outright.</li>
 *   <li><b>The key comes from the provider's published set</b> (JWKS), by the
 *       token's {@code kid}, refetched at most every 30 seconds when a key is unknown —
 *       so a rotation is followed and a stream of junk is not an amplifier.</li>
 *   <li><b>Issuer, audience, expiry and nonce</b> must all be right. The nonce ties
 *       the token to the sign-in that began in this platform, which is what makes a
 *       stolen ID token worthless elsewhere.</li>
 *   <li><b>Discovery cannot redirect us.</b> The endpoints it names must be https
 *       and on the issuer's own host, so a tampered document cannot point the client
 *       secret at someone else.</li>
 * </ul>
 *
 * <p>Every call goes through {@link ResilientHttpExecutor}. Redeeming the code is
 * <b>never retried</b>: it works once, and a retry after a lost answer would be
 * refused as a replay. Nothing sensitive is logged — not the code, a token, the
 * client secret, or a response body.
 */
class OidcIdentityProvider implements OidcProvider {

    private static final Logger log = LoggerFactory.getLogger(OidcIdentityProvider.class);

    private static final String FAMILY = "identity";
    private static final Duration DISCOVERY_TTL = Duration.ofHours(1);
    private static final Duration JWKS_MIN_REFRESH = Duration.ofSeconds(30);
    /** Clocks differ by seconds; an ID token minutes out of date is still refused. */
    private static final Duration SKEW = Duration.ofSeconds(60);

    /** Errors that mean the code or the person was refused; anything else is our configuration. */
    private static final Set<String> REFUSED = Set.of("invalid_grant", "access_denied");

    private record Discovery(String authorizationEndpoint, String tokenEndpoint, String jwksUri,
                             Instant fetchedAt) {}
    private record Keys(JWKSet set, Instant fetchedAt) {}

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;
    private final OidcSettings settings;
    private final String integration;
    private final Clock clock;

    private volatile Discovery discovery;
    private volatile Keys keys;

    OidcIdentityProvider(RestTemplate http, ResilientHttpExecutor resilience,
                         ExternalApiEndpointResolver endpoints, OidcSettings settings,
                         String integration, Clock clock) {
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
        this.settings = settings;
        this.integration = integration;
        this.clock = clock;
    }

    @Override public String code() { return settings.code(); }

    @Override public String displayName() { return settings.displayName(); }

    // ------------------------------------------------------------- authorize

    @Override
    public URI authorizationUri(String redirectUri, String state, String nonce, String codeChallenge) {
        return UriComponentsBuilder.fromUriString(discovery().authorizationEndpoint())
            .queryParam("response_type", "code")
            .queryParam("client_id", settings.clientId())
            .queryParam("redirect_uri", redirectUri)
            .queryParam("scope", String.join(" ", settings.scopes()))
            .queryParam("state", state)
            .queryParam("nonce", nonce)
            .queryParam("code_challenge", codeChallenge)
            .queryParam("code_challenge_method", "S256")
            .build().encode().toUri();
    }

    // -------------------------------------------------------------- exchange

    @Override
    public Identity exchange(String code, String redirectUri, String codeVerifier, String expectedNonce) {
        JsonNode token = redeem(code, redirectUri, codeVerifier);
        String idToken = token.path("id_token").asText("");
        if (idToken.isBlank()) throw new OidcFailure(Kind.REJECTED, "no ID token in the response");
        return verify(idToken, expectedNonce);
    }

    private JsonNode redeem(String code, String redirectUri, String codeVerifier) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", redirectUri);
        form.add("code_verifier", codeVerifier);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (settings.tokenAuth() == OidcSettings.TokenAuth.BASIC) {
            // RFC 6749 §2.3.1: the id and secret are form-encoded before being joined.
            String pair = URLEncoder.encode(settings.clientId(), StandardCharsets.UTF_8) + ":"
                + URLEncoder.encode(settings.clientSecret(), StandardCharsets.UTF_8);
            headers.set(HttpHeaders.AUTHORIZATION, "Basic "
                + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8)));
        } else {
            form.add("client_id", settings.clientId());
            form.add("client_secret", settings.clientSecret());
        }

        String tokenEndpoint = discovery().tokenEndpoint();
        JsonNode answer = resilience.execute(
            OutboundCall.nonIdempotent(FAMILY, settings.code(), "token"),
            () -> http.postForObject(tokenEndpoint, new HttpEntity<>(form, headers), JsonNode.class),
            this::tokenFailure);
        if (answer == null) throw new OidcFailure(Kind.UNAVAILABLE, "empty token response");
        return answer;
    }

    /** Throws always: a failed redemption is never an answer. */
    private JsonNode tokenFailure(Throwable failure) {
        if (failure instanceof OidcFailure already) throw already;
        if (failure instanceof HttpClientErrorException refused) {
            String error = errorCodeOf(refused);
            if (REFUSED.contains(error)) {
                throw new OidcFailure(Kind.REJECTED, "the provider refused the code (" + error + ")");
            }
            // invalid_client, redirect_uri mismatch, invalid_scope…: the shopper did nothing
            // wrong; our configuration did. Said once, loudly, by code only.
            log.error("Identity provider {} rejected our token request ({}); single sign-on is "
                + "unavailable until the client settings are corrected", settings.code(), error);
            throw new OidcFailure(Kind.UNAVAILABLE, "the provider rejected our client settings (" + error + ")");
        }
        throw new OidcFailure(Kind.UNAVAILABLE, "token endpoint unreachable", failure);
    }

    private static String errorCodeOf(HttpClientErrorException e) {
        try {
            String body = e.getResponseBodyAsString();
            int at = body.indexOf("\"error\"");
            if (at < 0) return "unknown";
            int open = body.indexOf('"', body.indexOf(':', at) + 1);
            int close = body.indexOf('"', open + 1);
            return open < 0 || close < 0 ? "unknown" : body.substring(open + 1, close);
        } catch (RuntimeException ignored) {
            return "unknown";
        }
    }

    // ---------------------------------------------------------- ID token

    private Identity verify(String idToken, String expectedNonce) {
        SignedJWT jwt;
        try {
            jwt = SignedJWT.parse(idToken);
        } catch (ParseException e) {
            throw new OidcFailure(Kind.REJECTED, "ID token is not a signed JWT");
        }

        // Never take the algorithm from the token: it is the attacker's field.
        if (!JWSAlgorithm.RS256.equals(jwt.getHeader().getAlgorithm())) {
            throw new OidcFailure(Kind.REJECTED, "ID token algorithm is not RS256");
        }
        String kid = jwt.getHeader().getKeyID();
        if (kid == null || kid.isBlank()) throw new OidcFailure(Kind.REJECTED, "ID token names no key");

        RSAKey key = keyFor(kid);
        try {
            if (!jwt.verify(new RSASSAVerifier(key))) {
                throw new OidcFailure(Kind.REJECTED, "ID token signature is not valid");
            }
        } catch (JOSEException e) {
            throw new OidcFailure(Kind.REJECTED, "ID token signature could not be checked");
        }

        JWTClaimsSet claims;
        try {
            claims = jwt.getJWTClaimsSet();
        } catch (ParseException e) {
            throw new OidcFailure(Kind.REJECTED, "ID token claims are unreadable");
        }
        checkClaims(claims, expectedNonce);

        String subject = claims.getSubject();
        String email = stringClaim(claims, "email");
        return new Identity(subject, email, booleanClaim(claims, "email_verified"),
            stringClaim(claims, "name"));
    }

    private void checkClaims(JWTClaimsSet c, String expectedNonce) {
        Instant now = clock.instant();
        if (!settings.issuer().equals(c.getIssuer())) {
            throw new OidcFailure(Kind.REJECTED, "ID token issuer is not this provider's");
        }
        List<String> audience = c.getAudience();
        if (audience == null || !audience.contains(settings.clientId())) {
            throw new OidcFailure(Kind.REJECTED, "ID token is not for this application");
        }
        // OIDC Core §3.1.3.7: with several audiences, the authorized party must be us.
        if (audience.size() > 1 && !settings.clientId().equals(stringClaim(c, "azp"))) {
            throw new OidcFailure(Kind.REJECTED, "ID token authorized party is not this application");
        }
        Date exp = c.getExpirationTime();
        if (exp == null || exp.toInstant().plus(SKEW).isBefore(now)) {
            throw new OidcFailure(Kind.REJECTED, "ID token has expired");
        }
        Date nbf = c.getNotBeforeTime();
        if (nbf != null && nbf.toInstant().minus(SKEW).isAfter(now)) {
            throw new OidcFailure(Kind.REJECTED, "ID token is not valid yet");
        }
        Date iat = c.getIssueTime();
        if (iat != null && iat.toInstant().minus(SKEW).isAfter(now)) {
            throw new OidcFailure(Kind.REJECTED, "ID token was issued in the future");
        }
        String nonce = stringClaim(c, "nonce");
        if (nonce == null || expectedNonce == null || !MessageDigest.isEqual(
                nonce.getBytes(StandardCharsets.UTF_8), expectedNonce.getBytes(StandardCharsets.UTF_8))) {
            throw new OidcFailure(Kind.REJECTED, "ID token does not belong to this sign-in");
        }
        if (c.getSubject() == null || c.getSubject().isBlank()) {
            throw new OidcFailure(Kind.REJECTED, "ID token names no subject");
        }
    }

    private static String stringClaim(JWTClaimsSet claims, String name) {
        Object value = claims.getClaim(name);
        return value instanceof String s && !s.isBlank() ? s : null;
    }

    /** Providers send {@code email_verified} as a boolean; a few send the string "true". */
    private static boolean booleanClaim(JWTClaimsSet claims, String name) {
        Object value = claims.getClaim(name);
        if (value instanceof Boolean b) return b;
        return value instanceof String s && "true".equalsIgnoreCase(s);
    }

    // ---------------------------------------------------------------- JWKS

    private RSAKey keyFor(String kid) {
        Keys current = keys;
        JWK found = current == null ? null : current.set().getKeyByKeyId(kid);
        // Unknown key: the provider may have rotated. Refetch, but not more than
        // every 30 seconds, so a flood of bad tokens is not a flood at the provider.
        if (found == null && (current == null
                || current.fetchedAt().plus(JWKS_MIN_REFRESH).isBefore(clock.instant()))) {
            current = refreshKeys();
            found = current.set().getKeyByKeyId(kid);
        }
        if (!(found instanceof RSAKey rsa)) {
            throw new OidcFailure(Kind.REJECTED, "ID token is signed with an unknown key");
        }
        return rsa;
    }

    private synchronized Keys refreshKeys() {
        String uri = discovery().jwksUri();
        String json = resilience.execute(OutboundCall.idempotent(FAMILY, settings.code(), "jwks"),
            () -> http.getForObject(uri, String.class),
            failure -> { throw new OidcFailure(Kind.UNAVAILABLE, "key set unreachable", failure); });
        try {
            Keys fresh = new Keys(JWKSet.parse(json), clock.instant());
            keys = fresh;
            return fresh;
        } catch (ParseException | RuntimeException e) {
            throw new OidcFailure(Kind.UNAVAILABLE, "key set is unreadable");
        }
    }

    // ----------------------------------------------------------- discovery

    private Discovery discovery() {
        Discovery current = discovery;
        if (current != null && current.fetchedAt().plus(DISCOVERY_TTL).isAfter(clock.instant())) {
            return current;
        }
        return refreshDiscovery();
    }

    private synchronized Discovery refreshDiscovery() {
        Discovery current = discovery;
        if (current != null && current.fetchedAt().plus(DISCOVERY_TTL).isAfter(clock.instant())) {
            return current;
        }
        String base = endpoints.resolveBaseUrl(integration);
        String url = (base.endsWith("/") ? base.substring(0, base.length() - 1) : base)
            + "/.well-known/openid-configuration";

        JsonNode doc = resilience.execute(OutboundCall.idempotent(FAMILY, settings.code(), "discovery"),
            () -> http.getForObject(url, JsonNode.class),
            failure -> { throw new OidcFailure(Kind.UNAVAILABLE, "provider configuration unreachable", failure); });
        if (doc == null) throw new OidcFailure(Kind.UNAVAILABLE, "empty provider configuration");

        if (!settings.issuer().equals(doc.path("issuer").asText())) {
            throw new OidcFailure(Kind.UNAVAILABLE, "the provider's configuration names a different issuer");
        }
        Discovery fresh = new Discovery(
            sameHost(doc.path("authorization_endpoint").asText()),
            sameHost(doc.path("token_endpoint").asText()),
            sameHost(doc.path("jwks_uri").asText()), clock.instant());
        discovery = fresh;
        return fresh;
    }

    /**
     * An endpoint from discovery is used only if it is https and on the issuer's own
     * host. Otherwise a tampered document could aim the client secret, or the
     * authorization code, somewhere else. (Loopback http is allowed so a local test
     * provider works; nothing real lives there.)
     */
    private String sameHost(String endpoint) {
        URI uri;
        URI issuer;
        try {
            uri = URI.create(endpoint);
            issuer = URI.create(settings.issuer());
        } catch (IllegalArgumentException e) {
            throw new OidcFailure(Kind.UNAVAILABLE, "provider configuration has an unusable endpoint");
        }
        String host = uri.getHost();
        boolean secure = "https".equals(uri.getScheme())
            || ("http".equals(uri.getScheme()) && isLoopback(host));
        if (!secure || host == null || !host.equalsIgnoreCase(issuer.getHost())) {
            throw new OidcFailure(Kind.UNAVAILABLE,
                "provider configuration names an endpoint that is not https on the issuer's host");
        }
        return endpoint;
    }

    static boolean isLoopback(String host) {
        return "localhost".equals(host) || "127.0.0.1".equals(host) || "[::1]".equals(host);
    }
}
