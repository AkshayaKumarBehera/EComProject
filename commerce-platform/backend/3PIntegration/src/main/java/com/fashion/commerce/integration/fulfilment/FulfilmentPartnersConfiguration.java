package com.fashion.commerce.integration.fulfilment;

import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.http.BoundedRestTemplates;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Couriers (3PL) and drop-ship vendors, as sales' {@link FulfilmentDispatcher}s.
 *
 * <p>Each is registered only while its switch is on (see {@code Integration}); with
 * one off, a partner using that mode is refused at dispatch (422, no dispatcher
 * for the mode) rather than quietly sent through another route.
 *
 * <p>Generous budgets on purpose: a dispatch moves a real parcel, and a
 * timeout means re-dispatching it — waiting is usually cheaper than retrying.
 */
@Configuration
class FulfilmentPartnersConfiguration {

    @Bean
    @ConditionalOnIntegration(Integration.THIRD_PARTY_LOGISTICS)
    FulfilmentDispatcher thirdPartyLogisticsDispatcher(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.fulfilment.connect-timeout:5s}") Duration connectTimeout,
            @Value("${commerce.fulfilment.read-timeout:15s}") Duration readTimeout) {
        return new ThirdPartyLogisticsDispatcher(
            BoundedRestTemplates.of(builder, connectTimeout, readTimeout), resilience, endpoints);
    }

    @Bean
    @ConditionalOnIntegration(Integration.DROP_SHIP_VENDOR)
    FulfilmentDispatcher dropShipVendorDispatcher(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.fulfilment.connect-timeout:5s}") Duration connectTimeout,
            @Value("${commerce.fulfilment.read-timeout:15s}") Duration readTimeout) {
        return new DropShipVendorDispatcher(
            BoundedRestTemplates.of(builder, connectTimeout, readTimeout), resilience, endpoints);
    }
}
