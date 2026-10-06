package com.fashion.commerce.integration.search;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.search.api.SearchClusterClient;
import com.fashion.commerce.search.api.SearchClusterUnavailableException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.function.Supplier;

/**
 * {@link SearchClusterClient} over the OpenSearch / Elasticsearch REST API.
 *
 * <p>One client for both because the subset used — index creation,
 * {@code _bulk}, {@code _search} with bool/nested queries and aggregations,
 * {@code _delete_by_query} — is the same API on both, and the search suites
 * run against each to keep it that way.
 *
 * <p>Plain JSON over HTTP rather than either vendor's client library: the two
 * libraries are incompatible with each other, and either would bring its own
 * HTTP stack that bypasses {@link ResilientHttpExecutor} — no breaker, no
 * retry policy, no outbound log line.
 *
 * <p>Every call is idempotent — reads, writes keyed by document id, deletes —
 * so the resilience layer may retry them. A failure is never turned into an
 * empty result: it surfaces as {@link SearchClusterUnavailableException}.
 */
class HttpSearchClusterClient implements SearchClusterClient {

    /** Matches {@code external-apis.integrations.search} and the resilience4j configs. */
    static final String INTEGRATION = "search";

    /** Credentials; never logged, and {@link #toString()} does not print them. */
    record Credentials(String username, String password, String apiKey) {
        @Override public String toString() { return "Credentials[redacted]"; }
    }

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;
    private final String instanceKey;
    private final Credentials credentials;
    private final ObjectMapper json;

    HttpSearchClusterClient(RestTemplate http, ResilientHttpExecutor resilience,
                            ExternalApiEndpointResolver endpoints, String instanceKey,
                            Credentials credentials, ObjectMapper json) {
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
        this.instanceKey = instanceKey;
        this.credentials = credentials;
        this.json = json;
    }

    @Override
    public boolean ensureIndex(String indexName, String definitionJson) {
        boolean exists = call("index-exists", () -> {
            try {
                http.exchange(url(indexName, ""), HttpMethod.HEAD,
                    new HttpEntity<>(headers(MediaType.APPLICATION_JSON)), Void.class);
                return true;
            } catch (HttpClientErrorException.NotFound e) {
                return false;
            }
        });
        if (exists) return false;

        return call("index-create", () -> {
            try {
                http.exchange(url(indexName, ""), HttpMethod.PUT,
                    new HttpEntity<>(definitionJson, headers(MediaType.APPLICATION_JSON)), String.class);
                return true;
            } catch (HttpClientErrorException.BadRequest e) {
                // Another instance created it between the check and here.
                if (e.getResponseBodyAsString().contains("resource_already_exists_exception")) {
                    return false;
                }
                throw e;
            }
        });
    }

    /**
     * {@code _bulk} answers 200 even when individual actions were refused,
     * with {@code "errors": true}. Reading only the status would report a
     * mapping rejection as a successful write and leave the product unindexed
     * with nothing queued to retry it.
     */
    @Override
    public void bulk(String indexName, String ndjson, boolean waitForRefresh) {
        if (ndjson.isEmpty()) return;
        String refresh = waitForRefresh ? "?refresh=wait_for" : "";
        JsonNode response = call("bulk", () -> read(http.exchange(url(indexName, "/_bulk" + refresh),
            HttpMethod.POST, new HttpEntity<>(ndjson, headers(new MediaType("application", "x-ndjson"))),
            String.class).getBody()));
        if (response.path("errors").asBoolean(false)) {
            for (JsonNode item : response.path("items")) {
                JsonNode result = item.elements().next();
                int status = result.path("status").asInt(200);
                // A delete of something already gone is the outcome a delete wants.
                if (status >= 300 && !(status == 404 && item.has("delete"))) {
                    throw new SearchClusterUnavailableException("bulk",
                        result.path("error").path("type").asText("status " + status));
                }
            }
        }
    }

    @Override
    public void deleteByQuery(String indexName, JsonNode query, boolean refresh) {
        var body = json.createObjectNode().set("query", query);
        String refreshParam = refresh ? "&refresh=true" : "";
        call("delete-by-query", () -> http.exchange(
            url(indexName, "/_delete_by_query?conflicts=proceed" + refreshParam), HttpMethod.POST,
            new HttpEntity<>(write(body), headers(MediaType.APPLICATION_JSON)), String.class).getBody());
    }

    @Override
    public JsonNode search(String indexName, JsonNode body, String operation) {
        return call(operation, () -> read(http.exchange(url(indexName, "/_search"), HttpMethod.POST,
            new HttpEntity<>(write(body), headers(MediaType.APPLICATION_JSON)), String.class)
            .getBody()));
    }

    // ----------------------------------------------------------------- detail

    private <T> T call(String operation, Supplier<T> action) {
        OutboundCall call = OutboundCall.idempotent(INTEGRATION, instanceKey, operation);
        return resilience.execute(call, action, failure -> {
            if (failure instanceof SearchClusterUnavailableException unavailable) throw unavailable;
            throw new SearchClusterUnavailableException(operation, failure);
        });
    }

    private String url(String indexName, String path) {
        String base = endpoints.resolveBaseUrl(INTEGRATION);
        return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base)
            + "/" + indexName + path;
    }

    private HttpHeaders headers(MediaType contentType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (credentials.apiKey() != null && !credentials.apiKey().isBlank()) {
            headers.set(HttpHeaders.AUTHORIZATION, "ApiKey " + credentials.apiKey());
        } else if (credentials.username() != null && !credentials.username().isBlank()) {
            String pair = credentials.username() + ":"
                + (credentials.password() == null ? "" : credentials.password());
            headers.set(HttpHeaders.AUTHORIZATION, "Basic "
                + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8)));
        }
        return headers;
    }

    private JsonNode read(String body) {
        try {
            return json.readTree(body == null ? "{}" : body);
        } catch (IOException e) {
            throw new SearchClusterUnavailableException("parse", e);
        }
    }

    private String write(JsonNode body) {
        try {
            return json.writeValueAsString(body);
        } catch (IOException e) {
            throw new IllegalStateException("Unserialisable search request", e);
        }
    }
}
