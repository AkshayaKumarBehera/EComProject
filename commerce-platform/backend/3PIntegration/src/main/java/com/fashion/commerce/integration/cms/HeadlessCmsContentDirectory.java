package com.fashion.commerce.integration.cms;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ExternalContentDirectory;
import com.fashion.commerce.content.api.ContentUnavailableException;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Reads pages from the headless CMS.
 *
 * <p>Goes through {@link ExternalApiEndpointResolver} like every other outbound
 * integration, so this class never learns whether it is talking to the real CMS
 * or the mock — that is the environment's decision, made once, not a branch in
 * business code.
 *
 * <h2>What a failure may and may not become</h2>
 *
 * A 404 is an answer: the CMS is healthy and has nothing published for this
 * market, which becomes {@link ContentPage#notPublished}. Anything else —
 * timeout, connection refused, 5xx, an open breaker — becomes
 * {@link ContentUnavailableException}.
 *
 * <p>It is tempting to make the fallback an empty page, because a home page
 * without a hero still renders. That would be fabricating a business outcome
 * from a transport failure: the storefront would show a blank campaign slot, the
 * CMS outage would look like an editor who published nothing, and nobody would
 * be paged. The caller is told, and decides.
 */
class HeadlessCmsContentDirectory implements ExternalContentDirectory {

    private static final Logger log = LoggerFactory.getLogger(HeadlessCmsContentDirectory.class);

    /** The logical integration name, matching {@code external-apis.integrations.content}. */
    static final String INTEGRATION = "content";

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;

    HeadlessCmsContentDirectory(RestTemplate http, ResilientHttpExecutor resilience,
                                ExternalApiEndpointResolver endpoints) {
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
    }

    @Override
    public ContentPage page(String slug, ContentScope scope) {
        ContentScope requested = scope == null
            ? ContentScope.ofStore(null, null, null) : scope;

        // Idempotent: a page read has no effect, so a retried timeout costs a
        // duplicate request and nothing else. This is the case retries exist for.
        OutboundCall call = OutboundCall.idempotent(INTEGRATION, instanceKey(requested), "page");

        return resilience.execute(call,
            () -> fetch(slug, requested),
            failure -> { throw unavailable(slug, requested, failure); });
    }

    /**
     * One breaker per market, not one for "the CMS".
     *
     * <p>A CMS commonly fronts each market with its own space or project, and a
     * misconfigured new market must not open the breaker that serves the market
     * actually taking orders. Falls back to the website when there is no market,
     * so a store-only context still gets its own instance rather than sharing a
     * global one.
     */
    private static String instanceKey(ContentScope scope) {
        if (scope.marketCode() != null && !scope.marketCode().isBlank()) return scope.marketCode();
        if (scope.websiteCode() != null && !scope.websiteCode().isBlank()) return scope.websiteCode();
        if (scope.storeCode() != null && !scope.storeCode().isBlank()) return scope.storeCode();
        return "default";
    }

    private ContentPage fetch(String slug, ContentScope scope) {
        String url = UriComponentsBuilder.fromUriString(endpoints.resolveBaseUrl(INTEGRATION))
            .path("/pages/{slug}")
            // The whole context, because the same slug is a different page per
            // market — see ContentDirectory's note on why a store code is not
            // enough to identify a page.
            .queryParam("store", scope.storeCode())
            .queryParam("website", scope.websiteCode())
            .queryParam("market", scope.marketCode())
            .queryParam("country", scope.country())
            .queryParam("language", scope.language())
            .buildAndExpand(slug)
            .toUriString();

        try {
            return toPage(slug, http.getForObject(url, JsonNode.class));
        } catch (HttpClientErrorException.NotFound absent) {
            // A real answer from a healthy CMS, so it must not reach the
            // fallback: letting a 404 open the breaker would take the CMS out of
            // service because one market has no campaign this week.
            log.debug("No content published for {} in market {}", slug, scope.marketCode());
            return ContentPage.notPublished(slug);
        }
    }

    private ContentUnavailableException unavailable(String slug, ContentScope scope,
                                                    Throwable failure) {
        // The market and slug, never the CMS's credentials or the full URL with
        // its token query string.
        log.warn("Content unavailable for {} in market {}: {}",
            slug, scope.marketCode(), failure.toString());
        return new ContentUnavailableException(slug,
            "Content for '" + slug + "' could not be read", failure);
    }

    /**
     * Maps the CMS's payload without interpreting it.
     *
     * <p>Component fields are passed through as authored. Reshaping them here
     * would mean a platform release every time a template gains a field, which
     * is the coupling a headless CMS is bought to avoid.
     */
    private ContentPage toPage(String slug, JsonNode body) {
        if (body == null || body.isNull()) return ContentPage.notPublished(slug);

        List<ContentComponent> components = new ArrayList<>();
        JsonNode authored = body.path("components");
        for (int i = 0; i < authored.size(); i++) {
            JsonNode component = authored.get(i);
            components.add(new ContentComponent(
                component.path("id").asText(null),
                component.path("type").asText("unknown"),
                // The CMS's order is the editor's order. Falling back to the
                // array index keeps a payload without positions in the order it
                // was authored rather than an arbitrary one.
                component.path("position").asInt(i),
                fieldsOf(component.path("fields"))));
        }
        components.sort(java.util.Comparator.comparingInt(ContentComponent::position));

        return new ContentPage(slug, body.path("title").asText(null),
            body.path("published").asBoolean(true), List.copyOf(components));
    }

    private static Map<String, Object> fieldsOf(JsonNode fields) {
        Map<String, Object> values = new HashMap<>();
        if (fields == null || !fields.isObject()) return Map.copyOf(values);
        for (Iterator<Map.Entry<String, JsonNode>> it = fields.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> field = it.next();
            JsonNode value = field.getValue();
            // Scalars are unwrapped so the storefront gets a string rather than
            // a quoted one; anything structured is handed over as-is.
            if (value.isTextual()) values.put(field.getKey(), value.asText());
            else if (value.isNumber()) values.put(field.getKey(), value.numberValue());
            else if (value.isBoolean()) values.put(field.getKey(), value.asBoolean());
            else if (!value.isNull()) values.put(field.getKey(), value);
        }
        return Map.copyOf(values);
    }
}
