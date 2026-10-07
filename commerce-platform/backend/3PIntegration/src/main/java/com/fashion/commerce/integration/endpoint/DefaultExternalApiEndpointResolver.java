package com.fashion.commerce.integration.endpoint;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.List;

/**
 * Resolves an integration's base URL from configuration, and refuses to let a
 * production deployment point at a mock.
 */
@Component
@EnableConfigurationProperties(ExternalApiProperties.class)
class DefaultExternalApiEndpointResolver implements ExternalApiEndpointResolver {

    private static final Logger log = LoggerFactory.getLogger(DefaultExternalApiEndpointResolver.class);

    /** Profiles where talking to a mock is a deployment error, not a convenience. */
    private static final List<String> PRODUCTION_PROFILES = List.of("prod", "production");

    private final ExternalApiProperties properties;

    DefaultExternalApiEndpointResolver(ExternalApiProperties properties, Environment environment) {
        this.properties = properties;
        refuseMockInProduction(environment);
        announce();
    }

    @Override
    public URI resolve(String integration) {
        ExternalApiMode mode = properties.modeFor(integration);
        ExternalApiProperties.Integration config = properties.integration(integration);
        String baseUrl = config == null ? null
            : (mode == ExternalApiMode.MOCK ? config.getMock().getBaseUrl()
                                            : config.getReal().getBaseUrl());

        if (baseUrl == null || baseUrl.isBlank()) {
            // Failing here beats sending a request to "null/orders" and reading
            // the resulting 404 as the provider rejecting the payment.
            throw new IllegalStateException(
                "No %s base URL configured for integration '%s' — set external-apis.integrations.%s.%s.base-url"
                    .formatted(mode, integration, integration, mode.name().toLowerCase()));
        }
        return URI.create(baseUrl);
    }

    @Override
    public boolean isMocked(String integration) {
        return properties.modeFor(integration) == ExternalApiMode.MOCK;
    }

    /**
     * A production deployment pointed at a mock would take orders and money
     * against a server that invents its answers. Refusing to start is the only
     * safe response; a warning would be read after the fact.
     */
    private void refuseMockInProduction(Environment environment) {
        boolean production = Arrays.stream(environment.getActiveProfiles())
            .anyMatch(profile -> PRODUCTION_PROFILES.contains(profile.toLowerCase()));
        if (!production) return;

        if (properties.getDefaultMode() == ExternalApiMode.MOCK) {
            throw new IllegalStateException(
                "external-apis.default-mode is MOCK while a production profile is active");
        }
        properties.getIntegrations().forEach((name, config) -> {
            if (config.getMode() == ExternalApiMode.MOCK) {
                throw new IllegalStateException(
                    "external-apis.integrations." + name + ".mode is MOCK while a production profile is active");
            }
        });
    }

    /** Says plainly which integrations are mocked, so it is never a surprise. */
    private void announce() {
        List<String> mocked = properties.getIntegrations().keySet().stream()
            .filter(this::isMocked).sorted().toList();
        if (!mocked.isEmpty()) {
            log.warn("""

                ****************************************************************
                External integrations pointed at MOCKS: {}
                No real provider will be called for these. Set
                external-apis.integrations.<name>.mode=REAL to change that.
                ****************************************************************
                """, String.join(", ", mocked));
        }
    }
}
