package com.fashion.commerce.search.domain.engine;

/**
 * The index this deployment keeps on the cluster ({@code commerce.search.cluster}).
 *
 * <p>How the cluster is reached — URL, credentials, timeouts — is not here:
 * that is the 3PIntegration module's, under
 * {@code external-apis.integrations.search} and the same
 * {@code commerce.search.cluster} credentials.
 */
public record SearchClusterSettings(SearchEngineKind kind, String indexName, int shards,
                                    int replicas, boolean refreshOnWrite) {

    public SearchClusterSettings {
        if (indexName == null || !indexName.matches("^[a-z0-9][a-z0-9._-]{0,200}$")) {
            throw new IllegalStateException("commerce.search.cluster.index-name must be a lower-case "
                + "index name, not '" + indexName + "'");
        }
    }
}
