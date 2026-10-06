package com.fashion.commerce.integration.resilience;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-integration policy that Resilience4j's own configuration cannot express:
 * chiefly whether an operation may be retried at all.
 *
 * <p>Resilience4j decides <em>how</em> to retry (attempts, backoff); this decides
 * <em>whether</em>. That distinction has to live outside Resilience4j because it
 * is a property of the provider's contract, not of our policy — a gateway that
 * honours an idempotency key can be retried safely, and one that does not cannot
 * be retried at any backoff.
 */
@ConfigurationProperties(prefix = "external-api-resilience")
public class ExternalApiResilienceProperties {

    private Map<String, Integration> integrations = new HashMap<>();

    /** Applied when an integration has no entry of its own. */
    private Integration defaults = new Integration();

    public Map<String, Integration> getIntegrations() { return integrations; }
    public void setIntegrations(Map<String, Integration> integrations) { this.integrations = integrations; }

    public Integration getDefaults() { return defaults; }
    public void setDefaults(Integration defaults) { this.defaults = defaults; }

    public Integration forIntegration(String integration) {
        return integrations.getOrDefault(integration, defaults);
    }

    /**
     * Whether this specific call may be retried.
     *
     * <p>Three gates, all of which must pass: retry is enabled for the
     * integration, and either the call is idempotent or the integration has
     * explicitly said non-idempotent calls may still be retried.
     *
     * <p>{@code retryIdempotentOnly} defaults to {@code true} deliberately —
     * the safe answer for a payment or a shipment booking is "do not repeat
     * this", and an integration has to opt out of that on purpose.
     */
    public boolean retryAllowed(OutboundCall call) {
        Integration policy = forIntegration(call.integration());
        if (!policy.isRetryEnabled()) return false;
        return call.idempotent() || !policy.isRetryIdempotentOnly();
    }

    public static class Integration {
        private boolean retryEnabled = true;
        private boolean retryIdempotentOnly = true;
        /**
         * Whether to bound the caller's wait with a TimeLimiter on top of the
         * client's own socket timeouts. Off by default: for a blocking client
         * the socket timeout is the real mechanism, and a TimeLimiter adds a
         * thread hand-off whose abandoned work keeps running until that socket
         * timeout fires anyway. Turn it on where a hard caller-facing bound
         * matters more than that cost.
         */
        private boolean timeLimiterEnabled = false;

        public boolean isRetryEnabled() { return retryEnabled; }
        public void setRetryEnabled(boolean retryEnabled) { this.retryEnabled = retryEnabled; }

        public boolean isRetryIdempotentOnly() { return retryIdempotentOnly; }
        public void setRetryIdempotentOnly(boolean v) { this.retryIdempotentOnly = v; }

        public boolean isTimeLimiterEnabled() { return timeLimiterEnabled; }
        public void setTimeLimiterEnabled(boolean v) { this.timeLimiterEnabled = v; }
    }
}
