package com.fashion.commerceapimocks.configuration;

import com.fashion.commerceapimocks.scenario.MockScenario;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

/**
 * How the mock server behaves, per integration.
 *
 * <p>Strongly typed rather than scattered {@code @Value} lookups, so the whole
 * surface is discoverable in one place and a typo in a profile fails at binding
 * rather than at the one request that reads it.
 */
@ConfigurationProperties(prefix = "mock")
public class MockProperties {

    private boolean enabled = true;

    private String version = "1.0.0";

    /** Rejecting a disabled integration is safer than accidentally simulating it. */
    public boolean isIntegrationEnabled(String integration) {
        Integration config = integrations.get(integration);
        return config == null || config.getEnabled() == null || config.getEnabled();
    }

    /** Applied to any integration without an entry of its own. */
    private MockScenario defaultScenario = MockScenario.SUCCESS;

    private Response response = new Response();

    /**
     * Whether an {@code X-Mock-Scenario} header may override configuration.
     *
     * <p>Convenient in a test environment, and exactly what must never be
     * reachable anywhere real: it lets any caller make a payment provider
     * return 500 on demand. Off by default; the {@code local}, {@code test} and
     * {@code dev} profiles turn it on.
     */
    private boolean allowRequestScenarioOverride = false;

    private Map<String, Integration> integrations = new HashMap<>();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }

    public MockScenario getDefaultScenario() { return defaultScenario; }
    public void setDefaultScenario(MockScenario s) { this.defaultScenario = s; }

    public Response getResponse() { return response; }
    public void setResponse(Response response) { this.response = response; }

    public boolean isAllowRequestScenarioOverride() { return allowRequestScenarioOverride; }
    public void setAllowRequestScenarioOverride(boolean v) { this.allowRequestScenarioOverride = v; }

    public Map<String, Integration> getIntegrations() { return integrations; }
    public void setIntegrations(Map<String, Integration> integrations) { this.integrations = integrations; }

    /** Scenario configured for an integration, falling back to the global default. */
    public MockScenario scenarioFor(String integration) {
        Integration config = integrations.get(integration);
        return config == null || config.getScenario() == null ? defaultScenario : config.getScenario();
    }

    /** Delay configured for an integration, falling back to the global default. */
    public long delayMsFor(String integration) {
        Integration config = integrations.get(integration);
        return config == null || config.getDelayMs() == null ? response.getDelayMs() : config.getDelayMs();
    }

    /** Timeout duration configured for an integration, falling back to the global default. */
    public long timeoutMsFor(String integration) {
        Integration config = integrations.get(integration);
        return config == null || config.getTimeoutMs() == null
            ? response.getTimeoutMs() : config.getTimeoutMs();
    }

    public static class Response {
        private long delayMs = 0;
        /** How long a TIMEOUT scenario holds the request open. Longer than any client timeout. */
        private long timeoutMs = 60_000;
        /** How long a SLOW_RESPONSE scenario takes — slow enough to trip a slow-call threshold, but it answers. */
        private long slowMs = 5_000;

        public long getDelayMs() { return delayMs; }
        public void setDelayMs(long delayMs) { this.delayMs = delayMs; }
        public long getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(long timeoutMs) { this.timeoutMs = timeoutMs; }
        public long getSlowMs() { return slowMs; }
        public void setSlowMs(long slowMs) { this.slowMs = slowMs; }
    }

    public static class Integration {
        private Boolean enabled;
        private MockScenario scenario;
        private Long delayMs;
        private Long timeoutMs;

        public Boolean getEnabled() { return enabled; }
        public void setEnabled(Boolean enabled) { this.enabled = enabled; }
        public MockScenario getScenario() { return scenario; }
        public void setScenario(MockScenario scenario) { this.scenario = scenario; }
        public Long getDelayMs() { return delayMs; }
        public void setDelayMs(Long delayMs) { this.delayMs = delayMs; }
        public Long getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(Long timeoutMs) { this.timeoutMs = timeoutMs; }
    }
}
