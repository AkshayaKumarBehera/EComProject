package com.fashion.commerce.it;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.time.Duration;

/**
 * Real OpenSearch and Elasticsearch nodes for the engine suites.
 *
 * <p>One node per engine for the whole run, started on first use. The suites
 * that use them are tagged {@code search-engine} and excluded from the default
 * build — each image is over a gigabyte — and run with
 * {@code ./gradlew :app:test -PsearchEngines}, which CI does in its own job.
 */
final class SearchEngineContainers {

    private SearchEngineContainers() {}

    private static GenericContainer<?> openSearch;
    private static GenericContainer<?> elasticsearch;

    static synchronized GenericContainer<?> openSearch() {
        if (openSearch == null) {
            openSearch = new GenericContainer<>("opensearchproject/opensearch:2.18.0")
                .withEnv("discovery.type", "single-node")
                .withEnv("DISABLE_SECURITY_PLUGIN", "true")
                .withEnv("DISABLE_INSTALL_DEMO_CONFIG", "true")
                .withEnv("OPENSEARCH_JAVA_OPTS", "-Xms512m -Xmx512m")
                .withExposedPorts(9200)
                .waitingFor(Wait.forHttp("/").forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));
            openSearch.start();
        }
        return openSearch;
    }

    static synchronized GenericContainer<?> elasticsearch() {
        if (elasticsearch == null) {
            elasticsearch = new GenericContainer<>("docker.elastic.co/elasticsearch/elasticsearch:8.17.0")
                .withEnv("discovery.type", "single-node")
                .withEnv("xpack.security.enabled", "false")
                .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m")
                .withExposedPorts(9200)
                .waitingFor(Wait.forHttp("/").forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));
            elasticsearch.start();
        }
        return elasticsearch;
    }

    static String baseUrl(GenericContainer<?> node) {
        return "http://" + node.getHost() + ":" + node.getMappedPort(9200);
    }

    /** Points the application at {@code node} as {@code engine}, in its own index. */
    static void register(DynamicPropertyRegistry registry, String engine, GenericContainer<?> node) {
        registry.add("commerce.search.engine", () -> engine);
        registry.add("external-apis.integrations.search.mode", () -> "REAL");
        registry.add("external-apis.integrations.search.real.base-url", () -> baseUrl(node));
        registry.add("commerce.search.cluster.index-name", () -> "it-products-" + engine);
        registry.add("commerce.search.cluster.replicas", () -> "0");
        // Every write searchable before the assertion that follows it.
        registry.add("commerce.search.cluster.refresh-on-write", () -> "true");
    }

    /** Empties the index between tests; a missing index is already empty. */
    static void clear(GenericContainer<?> node, String engine) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        try {
            new RestTemplate().postForEntity(baseUrl(node) + "/it-products-" + engine
                    + "/_delete_by_query?refresh=true&conflicts=proceed",
                new HttpEntity<>("{\"query\":{\"match_all\":{}}}", headers), String.class);
        } catch (HttpClientErrorException.NotFound ignored) {
            // Not created yet.
        }
    }
}
