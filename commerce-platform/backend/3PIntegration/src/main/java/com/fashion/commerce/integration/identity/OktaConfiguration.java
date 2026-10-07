package com.fashion.commerce.integration.identity;

import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.http.BoundedRestTemplates;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import com.fashion.commerce.user.api.OidcProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Okta, for staff sign-in to the Backoffice — when {@code commerce.identity.okta.enabled}.
 *
 * <p>Okta is just an OpenID Connect provider here: the same adapter will serve Auth0
 * for customers, or Google or Azure AD, given its own settings. Password sign-in
 * stays available throughout, so a misconfigured or unreachable Okta locks nobody out.
 *
 * <p>Refuses to start half-configured: a provider with no secret would fail every
 * sign-in, which is better met at boot than at an operator's first attempt.
 */
@Configuration
class OktaConfiguration {

    @Bean
    @ConditionalOnIntegration(Integration.OKTA)
    OidcProvider oktaProvider(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.identity.okta.issuer:}") String issuer,
            @Value("${commerce.identity.okta.client-id:}") String clientId,
            @Value("${commerce.identity.okta.client-secret:}") String clientSecret,
            @Value("${commerce.identity.okta.scopes:openid email profile}") String scopes,
            @Value("${commerce.identity.okta.token-endpoint-auth:basic}") String tokenAuth,
            // A person is waiting on the redirect, so these are short.
            @Value("${commerce.identity.okta.connect-timeout:3s}") Duration connectTimeout,
            @Value("${commerce.identity.okta.read-timeout:5s}") Duration readTimeout) {
        OidcSettings settings = new OidcSettings("okta", "Okta", issuer.trim(), clientId.trim(),
            clientSecret.trim(), scopeList(scopes),
            OidcSettings.TokenAuth.valueOf(tokenAuth.trim().toUpperCase(Locale.ROOT)));

        // The authorization code and the client secret travel to this host.
        URI uri = URI.create(settings.issuer());
        if (!"https".equals(uri.getScheme())
                && !("http".equals(uri.getScheme()) && OidcIdentityProvider.isLoopback(uri.getHost()))) {
            throw new IllegalStateException("commerce.identity.okta.issuer must be https: " + issuer);
        }
        return new OidcIdentityProvider(BoundedRestTemplates.of(builder, connectTimeout, readTimeout),
            resilience, endpoints, settings, "identity-okta", Clock.systemUTC());
    }

    private static List<String> scopeList(String scopes) {
        return Arrays.stream(scopes.trim().split("\\s+")).filter(s -> !s.isEmpty()).toList();
    }
}
