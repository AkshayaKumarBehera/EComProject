package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fashion.commerce.shared.integration.ExternalApiEndpointResolver;
import com.fashion.commerce.shared.resilience.OutboundCall;
import com.fashion.commerce.shared.resilience.ResilientHttpExecutor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.function.Supplier;

/**
 * The REST calls the adapter makes, for OpenSearch and Elasticsearch alike.
 *
 * <p>One client for both because the subset used here — index creation,
 * {@code _bulk}, {@code _search} with bool/nested queries and aggregations,
 * {@code _delete_by_query} — is the same API on both, and the integration
 * tests run the same suite against each to keep it that way.
 *
 * <p>Plain JSON over HTTP rather than either vendor's client library: the two
 * libraries are incompatible with each other, and either would bring its own
 * HTTP stack that bypasses {@link ResilientHttpExecutor} — no breaker, no
 * retry policy, no outbound log line.
 *
 * <p>Every call is idempotent — reads, writes keyed by document id, deletes —
 * so the resilience layer may retry them. A failure is never turned into an
 * empty result: it surfaces as {@link SearchEngineUnavailableException}.
 */
public class SearchEngineClient {

    /** Matches {@code external-apis.integrations.search} and the resilience4j configs. */
    static final String INTEGRATION = "search";

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;
    private final SearchClusterSettings settings;
    private final ObjectMapper json;

    public SearchEngineClient(RestTemplate http, ResilientHttpExecutor resilience,
                              ExternalApiEndpointResolver endpoints, SearchClusterSettings settings,
                              ObjectMapper json) {
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
        this.settings = settings;
        this.json = json;
    }

    public SearchClusterSettings settings() { return settings; }

    // ------------------------------------------------------------------ index

    /**
     * Creates the index with its mapping if it does not exist.
     *
     * @return true when this call created it — an empty index the catalogue
     *         has to be rebuilt into
     */
    public boolean ensureIndex() {
        boolean exists = call("index-exists", () -> {
            try {
                http.exchange(url(""), HttpMethod.HEAD, new HttpEntity<>(headers(MediaType.APPLICATION_JSON)),
                    Void.class);
                return true;
            } catch (HttpClientErrorException.NotFound e) {
                return false;
            }
        });
        if (exists) return false;

        String body = indexDefinition();
        return call("index-create", () -> {
            try {
                http.exchange(url(""), HttpMethod.PUT,
                    new HttpEntity<>(body, headers(MediaType.APPLICATION_JSON)), String.class);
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

    /** The mapping resource, with this deployment's shard and replica counts. */
    private String indexDefinition() {
        try (InputStream in = new ClassPathResource("search/engine-index.json").getInputStream()) {
            ObjectNode definition = (ObjectNode) json.readTree(new String(in.readAllBytes(),
                StandardCharsets.UTF_8));
            ObjectNode indexSettings = (ObjectNode) definition.path("settings");
            indexSettings.put("number_of_shards", settings.shards());
            indexSettings.put("number_of_replicas", settings.replicas());
            return json.writeValueAsString(definition);
        } catch (IOException e) {
            throw new IllegalStateException("search/engine-index.json is unreadable", e);
        }
    }

    // ------------------------------------------------------------------ write

    /**
     * Sends a {@code _bulk} body and fails if any action in it failed.
     *
     * <p>{@code _bulk} answers 200 even when individual actions were refused,
     * with {@code "errors": true}. Reading only the status would report a
     * mapping rejection as a successful write and leave the product unindexed
     * with nothing queued to retry it.
     */
    public void bulk(String ndjson) {
        if (ndjson.isEmpty()) return;
        String refresh = settings.refreshOnWrite() ? "?refresh=wait_for" : "";
        JsonNode response = call("bulk", () -> read(http.exchange(url("/_bulk" + refresh),
            HttpMethod.POST, new HttpEntity<>(ndjson, headers(new MediaType("application", "x-ndjson"))),
            String.class).getBody()));
        if (response.path("errors").asBoolean(false)) {
            for (JsonNode item : response.path("items")) {
                JsonNode result = item.elements().next();
                int status = result.path("status").asInt(200);
                // A delete of something already gone is the outcome a delete wants.
                if (status >= 300 && !(status == 404 && item.has("delete"))) {
                    throw new SearchEngineUnavailableException("bulk",
                        result.path("error").path("type").asText("status " + status));
                }
            }
        }
    }

    public void deleteByQuery(ObjectNode query) {
        ObjectNode body = json.createObjectNode().set("query", query);
        String refresh = settings.refreshOnWrite() ? "&refresh=true" : "";
        call("delete-by-query", () -> http.exchange(url("/_delete_by_query?conflicts=proceed" + refresh),
            HttpMethod.POST, new HttpEntity<>(write(body), headers(MediaType.APPLICATION_JSON)),
            String.class).getBody());
    }

    // ------------------------------------------------------------------- read

    public JsonNode search(ObjectNode body, String operation) {
        return call(operation, () -> read(http.exchange(url("/_search"), HttpMethod.POST,
            new HttpEntity<>(write(body), headers(MediaType.APPLICATION_JSON)), String.class)
            .getBody()));
    }

    // ----------------------------------------------------------------- detail

    private <T> T call(String operation, Supplier<T> action) {
        OutboundCall call = OutboundCall.idempotent(INTEGRATION, settings.kind().instanceKey(),
            operation);
        return resilience.execute(call, action, failure -> {
            if (failure instanceof SearchEngineUnavailableException unavailable) throw unavailable;
            throw new SearchEngineUnavailableException(operation, failure);
        });
    }

    private String url(String path) {
        String base = endpoints.resolveBaseUrl(INTEGRATION);
        return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base)
            + "/" + settings.indexName() + path;
    }

    private HttpHeaders headers(MediaType contentType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType);
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
        if (settings.apiKey() != null && !settings.apiKey().isBlank()) {
            headers.set(HttpHeaders.AUTHORIZATION, "ApiKey " + settings.apiKey());
        } else if (settings.username() != null && !settings.username().isBlank()) {
            String pair = settings.username() + ":" + (settings.password() == null ? "" : settings.password());
            headers.set(HttpHeaders.AUTHORIZATION, "Basic "
                + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8)));
        }
        return headers;
    }

    private JsonNode read(String body) {
        try {
            return json.readTree(body == null ? "{}" : body);
        } catch (IOException e) {
            throw new SearchEngineUnavailableException("parse", e);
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
