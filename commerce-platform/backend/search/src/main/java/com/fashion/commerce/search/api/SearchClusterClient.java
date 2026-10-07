package com.fashion.commerce.search.api;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * The REST calls the search module makes to an OpenSearch or Elasticsearch
 * cluster, when {@code commerce.search.engine} selects one.
 *
 * <p>Search owns what is sent — the mapping, the documents, the queries.
 * How the cluster is reached (URL, credentials, timeouts, circuit breaker)
 * is implemented in the 3PIntegration module. Every operation is idempotent.
 *
 * @throws SearchClusterUnavailableException from any method, when the
 *         cluster did not answer or refused the request
 */
public interface SearchClusterClient {

    /** Creates the index from its JSON definition if missing; true when this call created it. */
    boolean ensureIndex(String indexName, String definitionJson);

    /**
     * Sends a {@code _bulk} body, failing if any action in it failed.
     *
     * @param waitForRefresh make the writes searchable before returning
     */
    void bulk(String indexName, String ndjson, boolean waitForRefresh);

    void deleteByQuery(String indexName, JsonNode query, boolean refresh);

    /** @param operation names the call in the outbound log and metrics */
    JsonNode search(String indexName, JsonNode body, String operation);
}
