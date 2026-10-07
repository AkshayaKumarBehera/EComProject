package com.fashion.commerce.integration.captcha;

import com.fasterxml.jackson.databind.JsonNode;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.user.api.CaptchaVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Set;

/**
 * {@link CaptchaVerifier} over a provider's {@code siteverify} endpoint.
 *
 * <p><b>Not retried.</b> A captcha token is single-use: if the first attempt
 * reached the provider and only the answer was lost, a retry is told the token
 * is a duplicate and rejects a perfectly good human. The call is marked
 * non-idempotent, so the resilience layer never repeats it, and a person who
 * hits a transient failure solves a fresh challenge instead.
 *
 * <p><b>Fails closed.</b> Every way of not getting an answer is
 * {@link Outcome#UNAVAILABLE} — never passed.
 *
 * <p>The token and the secret are never logged. A refused secret is reported by
 * the provider's error code only, so a misconfiguration is visible without
 * putting the secret in a log line.
 */
class SiteVerifyCaptchaVerifier implements CaptchaVerifier {

    private static final Logger log = LoggerFactory.getLogger(SiteVerifyCaptchaVerifier.class);

    /**
     * Provider error codes that mean <em>we</em> are wrong, not the shopper:
     * answering FAILED for these would tell every real customer they are a bot
     * for as long as the secret stays wrong.
     */
    private static final Set<String> OUR_FAULT = Set.of(
        "missing-input-secret", "invalid-input-secret", "bad-request", "invalid-parsed-secret",
        "missing-secret", "invalid-secret", "sitekey-secret-mismatch", "invalid-or-already-seen-sitekey");

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;
    private final CaptchaProvider provider;
    private final String siteKey;
    private final String secretKey;

    SiteVerifyCaptchaVerifier(RestTemplate http, ResilientHttpExecutor resilience,
                              ExternalApiEndpointResolver endpoints, CaptchaProvider provider,
                              String siteKey, String secretKey) {
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
        this.provider = provider;
        this.siteKey = siteKey;
        this.secretKey = secretKey;
    }

    @Override public String provider() { return provider.code(); }

    @Override public String siteKey() { return siteKey; }

    @Override
    public Outcome verify(String token) {
        // Nothing to check, so nothing to send: a blank token is not a question
        // worth putting to a third party.
        if (token == null || token.isBlank()) return Outcome.FAILED;

        OutboundCall call = OutboundCall.nonIdempotent("captcha", provider.code(), "siteverify");
        return resilience.execute(call, () -> siteVerify(token), failure -> Outcome.UNAVAILABLE);
    }

    private Outcome siteVerify(String token) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", secretKey);
        form.add("response", token);
        // hCaptcha asks for the site key too, so a token minted for another site is refused.
        if (provider == CaptchaProvider.HCAPTCHA) form.add("sitekey", siteKey);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        JsonNode answer = http.postForObject(endpoints.resolveBaseUrl(provider.integration()),
            new HttpEntity<>(form, headers), JsonNode.class);
        if (answer == null) throw new IllegalStateException("empty answer");

        if (answer.path("success").asBoolean(false)) return Outcome.PASSED;

        for (JsonNode code : answer.path("error-codes")) {
            if (OUR_FAULT.contains(code.asText())) {
                log.error("Captcha provider {} refused our credentials ({}); registrations "
                    + "that require a captcha are being refused until this is fixed",
                    provider.code(), code.asText());
                // Thrown so the executor logs it as a failed call and answers UNAVAILABLE.
                throw new IllegalStateException("captcha provider rejected our configuration");
            }
        }
        return Outcome.FAILED;
    }
}
