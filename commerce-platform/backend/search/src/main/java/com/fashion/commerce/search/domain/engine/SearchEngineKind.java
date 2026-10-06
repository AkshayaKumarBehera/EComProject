package com.fashion.commerce.search.domain.engine;

import java.util.Locale;

/** Which engine serves product search ({@code commerce.search.engine}). */
public enum SearchEngineKind {
    POSTGRES, OPENSEARCH, ELASTICSEARCH;

    public static SearchEngineKind from(String value) {
        String v = value == null || value.isBlank() ? "postgres" : value.trim().toLowerCase(Locale.ROOT);
        return switch (v) {
            case "postgres", "postgresql" -> POSTGRES;
            case "opensearch" -> OPENSEARCH;
            case "elasticsearch" -> ELASTICSEARCH;
            // Refuses to start rather than guessing: a typo here would otherwise
            // run the shop on an engine nobody chose.
            default -> throw new IllegalStateException(
                "commerce.search.engine must be postgres, opensearch or elasticsearch, not '"
                    + value + "'");
        };
    }

    public boolean isCluster() { return this != POSTGRES; }

    /** The breaker instance key: one per engine kind, so the two never share a breaker. */
    public String instanceKey() { return name().toLowerCase(Locale.ROOT); }
}
