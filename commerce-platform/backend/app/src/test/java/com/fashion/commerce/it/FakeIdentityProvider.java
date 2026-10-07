package com.fashion.commerce.it;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * An OpenID Connect provider on localhost, strict enough to be worth testing against.
 *
 * <p>Not a mock that says yes. It behaves the way Okta does where it matters: it
 * remembers each authorization request's PKCE challenge and nonce, redeems a code
 * only once, only for the redirect URI it was issued to, only with the verifier
 * that hashes to the stored challenge, and only for the right client — and signs
 * the ID token with a real RSA key. So a platform that got PKCE, the nonce or the
 * client authentication wrong fails here the way it would against the real thing.
 */
final class FakeIdentityProvider implements AutoCloseable {

    static final String CLIENT_ID = "0oa-it-client";
    static final String CLIENT_SECRET = "it-client-secret-value";

    /** Who the person at the keyboard turns out to be, set per sign-in by the test. */
    record Person(String subject, String email, boolean emailVerified, String name) {}

    private record Issued(String clientId, String redirectUri, String challenge, String nonce, Person person) {}

    private final HttpServer server;
    private final RSAKey key;
    private final String issuer;
    private final Map<String, Issued> codes = new ConcurrentHashMap<>();
    private final AtomicInteger tokenCalls = new AtomicInteger();

    /** When set, every endpoint answers 500: the provider is down. */
    volatile boolean down = false;
    /** When set, the token endpoint answers invalid_client: our credentials are wrong. */
    volatile boolean rejectClient = false;

    FakeIdentityProvider() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("it-key").generate();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        issuer = "http://127.0.0.1:" + server.getAddress().getPort() + "/oauth2/default";
        server.createContext("/oauth2/default/.well-known/openid-configuration", this::discovery);
        server.createContext("/oauth2/default/v1/keys", this::keys);
        server.createContext("/oauth2/default/v1/token", this::token);
        server.start();
    }

    String issuer() { return issuer; }

    int tokenCalls() { return tokenCalls.get(); }

    // -------------------------------------------------- the browser's part

    /**
     * What the person does at the provider: given the platform's redirect, sign in as
     * {@code person} and return the callback URL the provider would send the browser to.
     */
    URI approve(URI authorizationRedirect, Person person) {
        Map<String, String> q = query(authorizationRedirect);
        if (!"code".equals(q.get("response_type")) || !"S256".equals(q.get("code_challenge_method"))
                || q.get("code_challenge") == null || q.get("nonce") == null || q.get("state") == null
                || !CLIENT_ID.equals(q.get("client_id"))) {
            throw new AssertionError("The platform's authorization request is not a PKCE code request: " + q.keySet());
        }
        String code = UUID.randomUUID().toString();
        codes.put(code, new Issued(q.get("client_id"), q.get("redirect_uri"), q.get("code_challenge"),
            q.get("nonce"), person));
        return URI.create(q.get("redirect_uri") + "?code=" + code + "&state=" + q.get("state"));
    }

    /** The authorization request exactly as the platform sent it, for assertions. */
    static Map<String, String> query(URI uri) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String pair : uri.getRawQuery().split("&")) {
            String[] kv = pair.split("=", 2);
            out.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return out;
    }

    // ---------------------------------------------------- the provider's part

    private void discovery(HttpExchange x) throws IOException {
        if (down) { respond(x, 500, "{}"); return; }
        respond(x, 200, ("{\"issuer\":\"%s\",\"authorization_endpoint\":\"%s/v1/authorize\","
            + "\"token_endpoint\":\"%s/v1/token\",\"jwks_uri\":\"%s/v1/keys\"}")
            .formatted(issuer, issuer, issuer, issuer));
    }

    private void keys(HttpExchange x) throws IOException {
        if (down) { respond(x, 500, "{}"); return; }
        respond(x, 200, new JWKSet(key.toPublicJWK()).toString());
    }

    private void token(HttpExchange x) throws IOException {
        tokenCalls.incrementAndGet();
        if (down) { respond(x, 500, "{}"); return; }
        if (rejectClient) { respond(x, 401, "{\"error\":\"invalid_client\"}"); return; }

        // Client authentication: HTTP Basic, as Okta's web-app default.
        String auth = x.getRequestHeaders().getFirst("Authorization");
        String expected = "Basic " + Base64.getEncoder().encodeToString(
            (CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
        if (!expected.equals(auth)) { respond(x, 401, "{\"error\":\"invalid_client\"}"); return; }

        Map<String, String> form = query(URI.create("x://x?" + new String(x.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8)));
        // One redemption: removed whether or not it then succeeds, as a real provider treats a used code.
        Issued issued = codes.remove(form.get("code"));
        if (issued == null || !"authorization_code".equals(form.get("grant_type"))) {
            respond(x, 400, "{\"error\":\"invalid_grant\"}"); return;
        }
        if (!issued.redirectUri().equals(form.get("redirect_uri"))
                || !issued.clientId().equals(CLIENT_ID)) {
            respond(x, 400, "{\"error\":\"invalid_grant\"}"); return;
        }
        // PKCE: the verifier must hash to the challenge the authorization request carried.
        String verifier = form.get("code_verifier");
        if (verifier == null || !MessageDigest.isEqual(
                s256(verifier).getBytes(StandardCharsets.US_ASCII),
                issued.challenge().getBytes(StandardCharsets.US_ASCII))) {
            respond(x, 400, "{\"error\":\"invalid_grant\",\"error_description\":\"PKCE verification failed\"}");
            return;
        }

        try {
            respond(x, 200, "{\"token_type\":\"Bearer\",\"access_token\":\"opaque\",\"id_token\":\""
                + idToken(issued) + "\"}");
        } catch (Exception e) {
            respond(x, 500, "{}");
        }
    }

    private String idToken(Issued issued) throws Exception {
        Person p = issued.person();
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer(issuer).audience(CLIENT_ID)
            .subject(p.subject()).claim("email", p.email()).claim("email_verified", p.emailVerified())
            .claim("name", p.name()).claim("nonce", issued.nonce())
            .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300))).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("it-key").build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String s256(String verifier) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void respond(HttpExchange x, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("Content-Type", "application/json");
        x.sendResponseHeaders(status, bytes.length);
        x.getResponseBody().write(bytes);
        x.close();
    }

    @Override public void close() { server.stop(0); }

}
