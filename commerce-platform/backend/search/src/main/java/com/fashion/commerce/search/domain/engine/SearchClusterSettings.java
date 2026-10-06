package com.fashion.commerce.search.domain.engine;

import java.time.Duration;

/**
 * How to reach and shape the cluster index ({@code commerce.search.cluster}).
 *
 * <p>The cluster's URL is not here: like every outbound endpoint it comes from
 * {@code external-apis.integrations.search}, through the endpoint resolver.
 */
public record SearchClusterSettings(SearchEngineKind kind, String indexName, String username,
                                    String password, String apiKey, int shards, int replicas,
                                    boolean refreshOnWrite, Duration connectTimeout,
                                    Duration readTimeout) {

    public SearchClusterSettings {
        if (indexName == null || !indexName.matches("^[a-z0-9][a-z0-9._-]{0,200}$")) {
            throw new IllegalStateException("commerce.search.cluster.index-name must be a lower-case "
                + "index name, not '" + indexName + "'");
        }
    }

    /** Never prints the password or key: records print every component by default. */
    @Override
    public String toString() {
        return "SearchClusterSettings[kind=" + kind + ", indexName=" + indexName
            + ", auth=" + (apiKey != null && !apiKey.isBlank() ? "api-key"
                : username != null && !username.isBlank() ? "basic" : "none") + "]";
    }
}
