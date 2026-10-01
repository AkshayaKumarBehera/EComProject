package com.fashion.commerce.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * The application's cache manager.
 *
 * <p>In-process Caffeine, not a shared cache. What is cached here is commerce
 * configuration — small, read on every request, and cheap to rebuild — so the
 * network hop to a shared store would cost more than the query it replaces. It
 * also means each instance expires independently, which is why staleness is
 * bounded by a TTL as well as by eviction: see {@code CommerceConfigurationCaches}.
 *
 * <p>Everything is bounded. An unbounded cache in front of a lookup keyed on
 * anything a client can influence is a memory leak with a request interface.
 */
@Configuration
@EnableCaching
@ConfigurationProperties("commerce.cache")
public class CacheConfig {

    /**
     * How long an entry may outlive a change that was not evicted.
     *
     * <p>A minute is short enough that a missed eviction is an inconvenience
     * rather than an incident, and long enough that the cache still absorbs the
     * request volume it exists for. Configurable because the right answer
     * depends on how often the deployment's operators change configuration —
     * and because a test needs to be able to make it irrelevant.
     */
    private Duration ttl = Duration.ofMinutes(1);

    /**
     * Entries per cache.
     *
     * <p>Sized for "every website, market and market configuration a deployment
     * has, several times over" rather than for growth: the working set is
     * operator-created rows, not customer data. The bound's real job is to keep
     * a caller who probes with unknown keys from growing the heap.
     */
    private int maximumSize = 2_000;

    @Bean
    CaffeineCacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setCaffeine(Caffeine.newBuilder()
            .expireAfterWrite(ttl)
            .maximumSize(maximumSize));
        // Null results are cached: "this store has no unambiguous website" is an
        // answer worth keeping. The lookups where a cached miss would be a
        // liability opt out individually, with `unless`.
        manager.setAllowNullValues(true);
        return manager;
    }

    public Duration getTtl() { return ttl; }
    public void setTtl(Duration ttl) { this.ttl = ttl; }
    public int getMaximumSize() { return maximumSize; }
    public void setMaximumSize(int maximumSize) { this.maximumSize = maximumSize; }
}
