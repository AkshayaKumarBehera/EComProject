package com.fashion.commerce.integration.identity;

import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.ExternalApiResilienceProperties;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.user.api.OidcFailure;
import com.fashion.commerce.user.api.OidcFailure.Kind;
import com.fashion.commerce.user.api.OidcProvider.Identity;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * The OpenID Connect adapter, against a provider that signs real RS256 tokens.
 *
 * <p>What matters most is what it refuses. Every way of presenting a token that
 * should not be trusted — wrong issuer, wrong audience, expired, someone else's
 * sign-in (nonce), unsigned, signed with the public key as an HMAC secret, signed
 * by a stranger — is a case here, because a verifier that is only ever shown
 * good tokens has not been tested.
 */
class OidcIdentityProviderTest {

    private static final String ISSUER = "https://acme.okta.com/oauth2/default";
    private static final String CLIENT_ID = "0oa-client";
    private static final String SECRET = "very-secret-client-value";
    private static final String NONCE = "nonce-for-this-signin";
    private static final String REDIRECT = "https://admin.example.com/staff/auth/sso/okta/callback";
    private static final String AUTHORIZE = ISSUER + "/v1/authorize";
    private static final String TOKEN = ISSUER + "/v1/token";
    private static final String JWKS = ISSUER + "/v1/keys";
    private static final Instant NOW = Instant.parse("2026-10-07T12:00:00Z");

    /** A clock the tests can move, to test key-refresh timing and expiry. */
    static final class MutableClock extends Clock {
        Instant now = NOW;
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private static final ExternalApiEndpointResolver ENDPOINTS = new ExternalApiEndpointResolver() {
        @Override public URI resolve(String integration) { return URI.create(ISSUER); }
        @Override public boolean isMocked(String integration) { return false; }
    };

    private static ResilientHttpExecutor executor() {
        ExternalApiResilienceProperties policy = new ExternalApiResilienceProperties();
        policy.getDefaults().setRetryEnabled(true);   // as in production: no-retry must come from the call
        return new ResilientHttpExecutor(CircuitBreakerRegistry.ofDefaults(), RetryRegistry.ofDefaults(),
            BulkheadRegistry.ofDefaults(), TimeLimiterRegistry.ofDefaults(), policy,
            Executors.newSingleThreadScheduledExecutor());
    }

    private RSAKey key;          // the provider's real signing key
    private RSAKey stranger;     // someone else's
    private MutableClock clock;
    private MockRestServiceServer server;
    private OidcIdentityProvider provider;

    @BeforeEach
    void setUp() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("kid-1").generate();
        stranger = new RSAKeyGenerator(2048).keyID("kid-1").generate();   // same kid, different key
        clock = new MutableClock();
        provider = build(OidcSettings.TokenAuth.BASIC);
    }

    private OidcIdentityProvider build(OidcSettings.TokenAuth auth) {
        RestTemplate http = new RestTemplateBuilder().build();
        server = MockRestServiceServer.bindTo(http).ignoreExpectOrder(true).build();
        return new OidcIdentityProvider(http, executor(), ENDPOINTS,
            new OidcSettings("okta", "Okta", ISSUER, CLIENT_ID, SECRET,
                List.of("openid", "email", "profile"), auth), "identity-okta", clock);
    }

    // --------------------------------------------------------------- helpers

    private String discoveryJson(String issuer, String authorize, String token, String jwks) {
        return "{\"issuer\":\"%s\",\"authorization_endpoint\":\"%s\",\"token_endpoint\":\"%s\",\"jwks_uri\":\"%s\"}"
            .formatted(issuer, authorize, token, jwks);
    }

    private void discovery() {
        server.expect(ExpectedCount.manyTimes(), requestTo(ISSUER + "/.well-known/openid-configuration"))
            .andRespond(withSuccess(discoveryJson(ISSUER, AUTHORIZE, TOKEN, JWKS), MediaType.APPLICATION_JSON));
    }

    private void keySet(RSAKey... keys) {
        server.expect(ExpectedCount.manyTimes(), requestTo(JWKS))
            .andRespond(withSuccess(new JWKSet(List.of(keys)).toString(), MediaType.APPLICATION_JSON));
    }

    private JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer(ISSUER).audience(CLIENT_ID).subject("00u-subject")
            .claim("email", "ananya@example.com").claim("email_verified", true).claim("name", "Ananya Sen")
            .claim("nonce", NONCE).issueTime(Date.from(NOW)).expirationTime(Date.from(NOW.plusSeconds(300)));
    }

    private String sign(JWTClaimsSet claims, RSAKey signer) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("kid-1").build(), claims);
        jwt.sign(new RSASSASigner(signer));
        return jwt.serialize();
    }

    private String tokenResponse(String idToken) {
        return "{\"access_token\":\"opaque\",\"token_type\":\"Bearer\",\"id_token\":\"%s\"}".formatted(idToken);
    }

    private void tokenEndpointReturns(String idToken) {
        server.expect(requestTo(TOKEN)).andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(tokenResponse(idToken), MediaType.APPLICATION_JSON));
    }

    private OidcFailure refusal(String idToken) {
        // Fresh each time: the mock server takes no new expectations once it has served
        // a request, and a test may ask for two refusals.
        provider = build(OidcSettings.TokenAuth.BASIC);
        discovery();
        keySet(key);
        tokenEndpointReturns(idToken);
        return catchThrowableOfType(() -> provider.exchange("the-code", REDIRECT, "verifier", NONCE), OidcFailure.class);
    }

    private OidcFailure refusalOf(Consumer<JWTClaimsSet.Builder> tweak) throws Exception {
        JWTClaimsSet.Builder builder = claims();
        tweak.accept(builder);
        return refusal(sign(builder.build(), key));
    }

    private static String b64(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes());
    }

    // ------------------------------------------------------------ authorize

    @Test
    @DisplayName("the authorization URL asks for a code with PKCE, and carries state and nonce")
    void authorization_url() {
        discovery();

        URI uri = provider.authorizationUri(REDIRECT, "the-state", NONCE, "the-challenge");

        assertThat(uri.toString()).startsWith(AUTHORIZE + "?");
        // Decoded, so the test asserts what the provider will read, not one way of spelling it.
        var params = org.springframework.web.util.UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        java.util.function.Function<String, String> param = name ->
            java.net.URLDecoder.decode(params.getFirst(name), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(param.apply("response_type")).isEqualTo("code");
        assertThat(param.apply("client_id")).isEqualTo(CLIENT_ID);
        assertThat(param.apply("redirect_uri")).isEqualTo(REDIRECT);
        assertThat(param.apply("scope")).isEqualTo("openid email profile");
        assertThat(param.apply("state")).isEqualTo("the-state");
        assertThat(param.apply("nonce")).isEqualTo(NONCE);
        assertThat(param.apply("code_challenge")).isEqualTo("the-challenge");
        assertThat(param.apply("code_challenge_method")).isEqualTo("S256");
        assertThat(uri.toString()).doesNotContain(SECRET);   // the secret never goes in a URL
    }

    @Test
    @DisplayName("discovery that names a different issuer is refused")
    void discovery_issuer_must_match() {
        server.expect(requestTo(ISSUER + "/.well-known/openid-configuration")).andRespond(withSuccess(
            discoveryJson("https://evil.example.com", AUTHORIZE, TOKEN, JWKS), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.authorizationUri(REDIRECT, "s", "n", "c"))
            .isInstanceOfSatisfying(OidcFailure.class, e -> assertThat(e.kind()).isEqualTo(Kind.UNAVAILABLE));
    }

    @Test
    @DisplayName("an endpoint on another host — where the client secret would go — is refused")
    void discovery_endpoints_stay_on_the_issuers_host() {
        server.expect(requestTo(ISSUER + "/.well-known/openid-configuration")).andRespond(withSuccess(
            discoveryJson(ISSUER, AUTHORIZE, "https://evil.example.com/token", JWKS), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.authorizationUri(REDIRECT, "s", "n", "c"))
            .isInstanceOf(OidcFailure.class).hasMessageContaining("issuer's host");
    }

    @Test
    @DisplayName("an http endpoint is refused unless it is on localhost")
    void discovery_endpoints_must_be_https() {
        server.expect(requestTo(ISSUER + "/.well-known/openid-configuration")).andRespond(withSuccess(
            discoveryJson(ISSUER, "http://acme.okta.com/oauth2/default/v1/authorize", TOKEN, JWKS),
            MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.authorizationUri(REDIRECT, "s", "n", "c"))
            .isInstanceOf(OidcFailure.class);
    }

    // --------------------------------------------------------------- success

    @Test
    @DisplayName("a correctly signed token for this sign-in yields the identity")
    void happy_path() throws Exception {
        discovery();
        keySet(key);
        tokenEndpointReturns(sign(claims().build(), key));

        Identity who = provider.exchange("the-code", REDIRECT, "verifier", NONCE);

        assertThat(who.subject()).isEqualTo("00u-subject");
        assertThat(who.email()).isEqualTo("ananya@example.com");
        assertThat(who.emailVerified()).isTrue();
        assertThat(who.name()).isEqualTo("Ananya Sen");
    }

    @Test
    @DisplayName("the code is redeemed with the PKCE verifier and Basic client authentication")
    void token_request_shape() throws Exception {
        discovery();
        keySet(key);
        String basic = "Basic " + Base64.getEncoder().encodeToString((CLIENT_ID + ":" + SECRET).getBytes());
        server.expect(requestTo(TOKEN)).andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", basic))
            .andExpect(content().string(org.hamcrest.Matchers.allOf(
                org.hamcrest.Matchers.containsString("grant_type=authorization_code"),
                org.hamcrest.Matchers.containsString("code=the-code"),
                org.hamcrest.Matchers.containsString("code_verifier=the-verifier"),
                org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("client_secret")))))
            .andRespond(withSuccess(tokenResponse(sign(claims().build(), key)), MediaType.APPLICATION_JSON));

        provider.exchange("the-code", REDIRECT, "the-verifier", NONCE);

        server.verify();
    }

    @Test
    @DisplayName("with POST authentication the secret goes in the body, not a header")
    void post_authentication() throws Exception {
        OidcIdentityProvider post = build(OidcSettings.TokenAuth.POST);
        discovery();
        keySet(key);
        server.expect(requestTo(TOKEN))
            .andExpect(headerDoesNotExist("Authorization"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("client_secret=" + SECRET)))
            .andRespond(withSuccess(tokenResponse(sign(claims().build(), key)), MediaType.APPLICATION_JSON));

        post.exchange("the-code", REDIRECT, "verifier", NONCE);

        server.verify();
    }

    @Test
    @DisplayName("a provider that sends email_verified as the string \"true\" is understood")
    void email_verified_as_string() throws Exception {
        discovery();
        keySet(key);
        tokenEndpointReturns(sign(claims().claim("email_verified", "true").build(), key));

        assertThat(provider.exchange("c", REDIRECT, "v", NONCE).emailVerified()).isTrue();
    }

    @Test
    @DisplayName("an unverified email is reported as such, for the platform to refuse")
    void unverified_email_is_reported() throws Exception {
        discovery();
        keySet(key);
        tokenEndpointReturns(sign(claims().claim("email_verified", false).build(), key));

        assertThat(provider.exchange("c", REDIRECT, "v", NONCE).emailVerified()).isFalse();
    }

    // -------------------------------------------------- tokens that are refused

    @Test @DisplayName("a token from another issuer is refused")
    void wrong_issuer() throws Exception {
        assertThat(refusalOf(b -> b.issuer("https://evil.example.com")).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("a token issued for another application is refused")
    void wrong_audience() throws Exception {
        assertThat(refusalOf(b -> b.audience("someone-elses-client")).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("with several audiences, the authorized party must be this application")
    void several_audiences_need_azp() throws Exception {
        assertThat(refusalOf(b -> b.audience(List.of(CLIENT_ID, "other"))).kind()).isEqualTo(Kind.REJECTED);
        assertThat(refusalOf(b -> b.audience(List.of(CLIENT_ID, "other")).claim("azp", "other")).kind())
            .isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("an expired token is refused, beyond a minute of clock skew")
    void expired() throws Exception {
        assertThat(refusalOf(b -> b.expirationTime(Date.from(NOW.minusSeconds(120)))).kind())
            .isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("a token that expired seconds ago is tolerated: clocks differ")
    void small_skew_is_tolerated() throws Exception {
        discovery();
        keySet(key);
        tokenEndpointReturns(sign(claims().expirationTime(Date.from(NOW.minusSeconds(20))).build(), key));

        assertThat(provider.exchange("c", REDIRECT, "v", NONCE).subject()).isEqualTo("00u-subject");
    }

    @Test @DisplayName("a token with no expiry is refused")
    void no_expiry() throws Exception {
        assertThat(refusalOf(b -> b.expirationTime(null)).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("a token issued in the future is refused")
    void issued_in_the_future() throws Exception {
        assertThat(refusalOf(b -> b.issueTime(Date.from(NOW.plusSeconds(600)))).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("a token for a different sign-in — wrong nonce — is refused")
    void wrong_nonce() throws Exception {
        assertThat(refusalOf(b -> b.claim("nonce", "someone-elses-nonce")).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("a token with no nonce is refused: it could belong to any sign-in")
    void missing_nonce() throws Exception {
        assertThat(refusalOf(b -> b.claim("nonce", null)).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test @DisplayName("a token with no subject is refused")
    void no_subject() throws Exception {
        assertThat(refusalOf(b -> b.subject(null)).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test
    @DisplayName("a token signed by a stranger's key under the right key id is refused")
    void signed_by_a_stranger() throws Exception {
        assertThat(refusal(sign(claims().build(), stranger)).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test
    @DisplayName("an unsigned token (alg none) is refused")
    void unsigned() {
        String payload = b64("{\"iss\":\"%s\",\"aud\":\"%s\",\"sub\":\"x\",\"nonce\":\"%s\",\"exp\":%d}"
            .formatted(ISSUER, CLIENT_ID, NONCE, NOW.plusSeconds(300).getEpochSecond()));
        String none = b64("{\"alg\":\"none\",\"kid\":\"kid-1\"}") + "." + payload + ".";

        assertThat(refusal(none).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test
    @DisplayName("a token signed with the provider's PUBLIC key as an HMAC secret is refused")
    void algorithm_confusion() throws Exception {
        // The classic forgery: the verifier is told "HS256", and uses the public key as the secret.
        byte[] publicKeyBytes = key.toPublicJWK().toRSAPublicKey().getEncoded();
        byte[] secret = java.util.Arrays.copyOf(publicKeyBytes, 64);
        SignedJWT forged = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("kid-1").build(), claims().build());
        forged.sign(new MACSigner(secret));

        OidcFailure failure = refusal(forged.serialize());

        assertThat(failure.kind()).isEqualTo(Kind.REJECTED);
        assertThat(failure.getMessage()).contains("not RS256");
    }

    @Test
    @DisplayName("a token with no key id is refused")
    void no_kid() throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).build(), claims().build());
        jwt.sign(new RSASSASigner(key));

        assertThat(refusal(jwt.serialize()).kind()).isEqualTo(Kind.REJECTED);
    }

    @Test
    @DisplayName("garbage where a token should be is refused")
    void garbage() {
        assertThat(refusal("this.is.not-a-jwt").kind()).isEqualTo(Kind.REJECTED);
        assertThat(refusal("nonsense").kind()).isEqualTo(Kind.REJECTED);
    }

    @Test
    @DisplayName("a token response with no ID token is refused")
    void no_id_token() {
        discovery();
        server.expect(requestTo(TOKEN)).andRespond(withSuccess("{\"access_token\":\"x\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.exchange("c", REDIRECT, "v", NONCE))
            .isInstanceOfSatisfying(OidcFailure.class, e -> assertThat(e.kind()).isEqualTo(Kind.REJECTED));
    }

    // ----------------------------------------------------------- key rotation

    @Test
    @DisplayName("a rotated key is picked up by refetching the key set")
    void follows_rotation() throws Exception {
        RSAKey rotated = new RSAKeyGenerator(2048).keyID("kid-2").generate();
        discovery();
        // First the old set; later, after the 30-second floor, one that has the new key.
        server.expect(requestTo(JWKS)).andRespond(withSuccess(new JWKSet(key).toString(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(JWKS)).andRespond(withSuccess(new JWKSet(List.of(key, rotated)).toString(), MediaType.APPLICATION_JSON));

        // Both tokens, built up front: the mock takes no expectations after its first request.
        Instant later = NOW.plusSeconds(45);
        SignedJWT afterRotation = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("kid-2").build(),
            claims().issueTime(Date.from(later)).expirationTime(Date.from(later.plusSeconds(300))).build());
        afterRotation.sign(new RSASSASigner(rotated));
        tokenEndpointReturns(sign(claims().build(), key));
        tokenEndpointReturns(afterRotation.serialize());

        provider.exchange("c", REDIRECT, "v", NONCE);              // loads the old set
        clock.now = later;

        assertThat(provider.exchange("c", REDIRECT, "v", NONCE).subject()).isEqualTo("00u-subject");
        server.verify();
    }

    @Test
    @DisplayName("junk tokens cannot make the platform hammer the provider: one refetch per 30 seconds")
    void unknown_keys_do_not_amplify() throws Exception {
        discovery();
        server.expect(ExpectedCount.once(), requestTo(JWKS))
            .andRespond(withSuccess(new JWKSet(key).toString(), MediaType.APPLICATION_JSON));
        SignedJWT unknown = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("no-such-kid").build(), claims().build());
        unknown.sign(new RSASSASigner(key));
        for (int i = 0; i < 3; i++) tokenEndpointReturns(unknown.serialize());

        for (int i = 0; i < 3; i++) {
            assertThat(catchThrowableOfType(() -> provider.exchange("c", REDIRECT, "v", NONCE), OidcFailure.class)
                .kind()).isEqualTo(Kind.REJECTED);
        }

        server.verify();   // the key set was fetched once, not three times
    }

    // ------------------------------------------------------- token endpoint

    @Test @DisplayName("a refused code (invalid_grant) is REJECTED: the person may try again")
    void invalid_grant() {
        discovery();
        server.expect(requestTo(TOKEN)).andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
            .body("{\"error\":\"invalid_grant\",\"error_description\":\"code expired\"}"));

        assertThatThrownBy(() -> provider.exchange("c", REDIRECT, "v", NONCE))
            .isInstanceOfSatisfying(OidcFailure.class, e -> assertThat(e.kind()).isEqualTo(Kind.REJECTED));
    }

    @Test @DisplayName("our client being refused (invalid_client) is UNAVAILABLE, not the person's fault")
    void invalid_client() {
        discovery();
        server.expect(requestTo(TOKEN)).andRespond(withStatus(org.springframework.http.HttpStatus.UNAUTHORIZED)
            .contentType(MediaType.APPLICATION_JSON).body("{\"error\":\"invalid_client\"}"));

        assertThatThrownBy(() -> provider.exchange("c", REDIRECT, "v", NONCE))
            .isInstanceOfSatisfying(OidcFailure.class, e -> assertThat(e.kind()).isEqualTo(Kind.UNAVAILABLE));
    }

    @Test @DisplayName("a provider outage is UNAVAILABLE")
    void outage() {
        discovery();
        server.expect(requestTo(TOKEN)).andRespond(withServerError());

        assertThatThrownBy(() -> provider.exchange("c", REDIRECT, "v", NONCE))
            .isInstanceOfSatisfying(OidcFailure.class, e -> assertThat(e.kind()).isEqualTo(Kind.UNAVAILABLE));
    }

    @Test
    @DisplayName("redeeming the code is attempted once: it works once, and a retry would read as a replay")
    void code_redemption_is_never_retried() {
        discovery();
        server.expect(ExpectedCount.once(), requestTo(TOKEN)).andRespond(withServerError());

        assertThatThrownBy(() -> provider.exchange("c", REDIRECT, "v", NONCE)).isInstanceOf(OidcFailure.class);

        server.verify();
    }

    @Test
    @DisplayName("the client secret and the code appear in no failure message")
    void nothing_sensitive_in_messages() {
        discovery();
        server.expect(requestTo(TOKEN)).andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
            .body("{\"error\":\"invalid_request\",\"error_description\":\"bad " + SECRET + " the-code\"}"));

        OidcFailure failure = catchThrowableOfType(
            () -> provider.exchange("the-code", REDIRECT, "v", NONCE), OidcFailure.class);

        assertThat(failure.getMessage()).doesNotContain(SECRET).doesNotContain("the-code");
        assertThat(new OidcSettings("okta", "Okta", ISSUER, CLIENT_ID, SECRET, List.of("openid"),
            OidcSettings.TokenAuth.BASIC).toString()).doesNotContain(SECRET);
    }
}
