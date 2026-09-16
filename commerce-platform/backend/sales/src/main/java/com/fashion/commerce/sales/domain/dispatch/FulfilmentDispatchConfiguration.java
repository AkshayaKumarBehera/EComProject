package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.FulfilmentDispatcher;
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
    FulfilmentDispatcher thirdPartyLogisticsDispatcher(RestTemplateBuilder builder) {
        return new ThirdPartyLogisticsDispatcher(boundedClient(builder));
    }

    @Bean
    FulfilmentDispatcher dropShipVendorDispatcher(RestTemplateBuilder builder) {
        return new DropShipVendorDispatcher(boundedClient(builder));
    }

    /**
     * Bounded timeouts, for the same reason the payment gateways use them: an
     * unbounded call to a partner ties up a request thread indefinitely, and a
     * slow 3PL would take order dispatch down with it. Longer than the payment
     * budget — a warehouse booking API is routinely slower than a card
     * authorisation, and a timeout here means re-dispatching a real parcel.
     */
    private static RestTemplate boundedClient(RestTemplateBuilder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(15).toMillis());
        return builder.requestFactory(() -> factory).build();
    }
}
