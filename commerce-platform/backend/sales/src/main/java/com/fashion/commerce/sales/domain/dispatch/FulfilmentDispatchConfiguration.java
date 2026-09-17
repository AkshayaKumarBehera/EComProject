package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import com.fashion.commerce.shared.integration.ExternalApiEndpointResolver;
import com.fashion.commerce.shared.resilience.ResilientHttpExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/** Registers one dispatcher per fulfilment mode — see {@link FulfilmentDispatcherRegistry}. */
@Configuration
class FulfilmentDispatchConfiguration {

    @Bean
    FulfilmentDispatcher ownedDcDispatcher() {
        return new OwnedDcDispatcher();
    }

    @Bean
    FulfilmentDispatcher thirdPartyLogisticsDispatcher(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.fulfilment.connect-timeout:5s}") Duration connectTimeout,
            @Value("${commerce.fulfilment.read-timeout:15s}") Duration readTimeout) {
        return new ThirdPartyLogisticsDispatcher(
            boundedClient(builder, connectTimeout, readTimeout), resilience, endpoints);
    }

    @Bean
    FulfilmentDispatcher dropShipVendorDispatcher(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.fulfilment.connect-timeout:5s}") Duration connectTimeout,
            @Value("${commerce.fulfilment.read-timeout:15s}") Duration readTimeout) {
        return new DropShipVendorDispatcher(
            boundedClient(builder, connectTimeout, readTimeout), resilience, endpoints);
    }

    /**
     * Bounded timeouts, for the same reason the payment gateways use them: an
     * unbounded call to a partner ties up a request thread indefinitely, and a
     * slow 3PL would take order dispatch down with it. Longer than the payment
     * budget — a warehouse booking API is routinely slower than a card
     * authorisation, and a timeout here means re-dispatching a real parcel.
     */
    private static RestTemplate boundedClient(RestTemplateBuilder builder,
                                              Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return builder.requestFactory(() -> factory).build();
    }
}
