package com.fashion.commerce.integration.endpoint;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

/**
 * Where each external integration's endpoint comes from.
 *
 * <p>This is the only place in the platform that knows a mock server exists.
 * Business code calls an adapter, the adapter asks
 * {@link ExternalApiEndpointResolver} for a base URL, and the switch is a
 * <em>URL</em> — never a branch, never a second implementation class. That is
 * what lets the same adapter, with the same auth headers and the same JSON
 * parsing, run in every environment.
 *
 * <p>Keyed under {@code integrations} rather than directly under
 * {@code external-apis} so an integration can never collide with a setting name
 * — an integration called {@code default-mode} would otherwise be ambiguous.
 */
@ConfigurationProperties(prefix = "external-apis")
public class ExternalApiProperties {

    /** Applied to any integration that does not set its own mode. */
    private ExternalApiMode defaultMode = ExternalApiMode.REAL;

    private Map<String, Integration> integrations = new HashMap<>();

    public ExternalApiMode getDefaultMode() { return defaultMode; }
    public void setDefaultMode(ExternalApiMode defaultMode) { this.defaultMode = defaultMode; }

    public Map<String, Integration> getIntegrations() { return integrations; }
    public void setIntegrations(Map<String, Integration> integrations) { this.integrations = integrations; }

    /** The integration's own mode when set, otherwise the global default. */
    public ExternalApiMode modeFor(String integration) {
        Integration config = integrations.get(integration);
        return config == null || config.getMode() == null ? defaultMode : config.getMode();
    }

    public Integration integration(String name) { return integrations.get(name); }

    public static class Integration {
        private ExternalApiMode mode;
        private Endpoint real = new Endpoint();
        private Endpoint mock = new Endpoint();

        public ExternalApiMode getMode() { return mode; }
        public void setMode(ExternalApiMode mode) { this.mode = mode; }
        public Endpoint getReal() { return real; }
        public void setReal(Endpoint real) { this.real = real; }
        public Endpoint getMock() { return mock; }
        public void setMock(Endpoint mock) { this.mock = mock; }
    }

    public static class Endpoint {
        private String baseUrl;
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    }
}
