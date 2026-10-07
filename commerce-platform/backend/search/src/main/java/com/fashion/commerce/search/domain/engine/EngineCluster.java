package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fashion.commerce.search.api.SearchClusterClient;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * This deployment's search index on the cluster: its name, its mapping, and
 * whether writes wait to be searchable. The calls themselves go through
 * {@link SearchClusterClient}, implemented in the 3PIntegration module.
 */
public class EngineCluster {

    private final SearchClusterClient client;
    private final SearchClusterSettings settings;
    private final ObjectMapper json;

    public EngineCluster(SearchClusterClient client, SearchClusterSettings settings, ObjectMapper json) {
        this.client = client;
        this.settings = settings;
        this.json = json;
    }

    public SearchClusterSettings settings() { return settings; }

    /** Creates the index with its mapping if it does not exist; true when it was created. */
    public boolean ensureIndex() {
        return client.ensureIndex(settings.indexName(), indexDefinition());
    }

    public void bulk(String ndjson) {
        if (ndjson.isEmpty()) return;
        client.bulk(settings.indexName(), ndjson, settings.refreshOnWrite());
    }

    public void deleteByQuery(ObjectNode query) {
        client.deleteByQuery(settings.indexName(), query, settings.refreshOnWrite());
    }

    public JsonNode search(ObjectNode body, String operation) {
        return client.search(settings.indexName(), body, operation);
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
}
