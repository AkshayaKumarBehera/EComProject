package com.fashion.commerce.integration.resilience;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Wires the resilience layer. The circuit breaker, retry, bulkhead and
 * time-limiter registries themselves come from Resilience4j's Spring Boot
 * starter, configured entirely in {@code application.yml} — no policy value is
 * hardcoded here or anywhere else in Java.
 */
@Configuration
@EnableConfigurationProperties(ExternalApiResilienceProperties.class)
class ResilienceConfiguration {

    /**
     * Threads for the optional TimeLimiter hand-off.
     *
     * <p>Bounded, and small: only integrations that explicitly enable a time
     * limiter use it, and an unbounded pool here would defeat the bulkheads by
     * letting a slow provider accumulate threads without limit. Daemon threads
     * so a stuck outbound call cannot hold up shutdown.
     */
    @Bean(destroyMethod = "shutdownNow")
    ScheduledExecutorService outboundTimeLimiterScheduler() {
        return Executors.newScheduledThreadPool(8, runnable -> {
            Thread thread = new Thread(runnable, "outbound-timelimiter");
            thread.setDaemon(true);
            return thread;
        });
    }
}
