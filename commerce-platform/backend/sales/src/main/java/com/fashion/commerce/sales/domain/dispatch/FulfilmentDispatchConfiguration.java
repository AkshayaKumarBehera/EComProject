package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


/** Registers one dispatcher per fulfilment mode — see {@link FulfilmentDispatcherRegistry}. */
@Configuration
class FulfilmentDispatchConfiguration {

    /**
     * Sales' own dispatcher: the platform's warehouses. Couriers (3PL) and
     * drop-ship vendors are registered by the 3PIntegration module, and
     * {@link FulfilmentDispatcherRegistry} collects every dispatcher by mode.
     */
    @Bean
    FulfilmentDispatcher ownedDcDispatcher() {
        return new OwnedDcDispatcher();
    }
}
