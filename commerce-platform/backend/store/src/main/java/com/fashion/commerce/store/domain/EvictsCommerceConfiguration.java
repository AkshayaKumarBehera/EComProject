package com.fashion.commerce.store.domain;

import org.springframework.cache.annotation.CacheEvict;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * This method changes commerce configuration, so every resolution cache is dropped.
 *
 * <p>A meta-annotation rather than a repeated {@code @CacheEvict} for two
 * reasons. Annotation array elements cannot reference a shared {@code String[]}
 * constant, so the literal list would otherwise be copied to every one of the
 * store module's ~50 write methods — and a list copied fifty times is a list
 * that is wrong in one of them the first time a cache is added. And the name
 * says what the method does to the caches, which the raw annotation does not.
 *
 * <p>Applied to the store module's own admin services rather than to the audited
 * façades above them. Those services are the choke point every configuration
 * write passes through whoever calls them — a façade, a controller, a test, a
 * future importer — so eviction cannot be bypassed by adding another caller.
 *
 * <p>Evicts on rollback too, because {@code @CacheEvict} runs whether or not the
 * transaction commits. Over-eviction costs a few queries; the alternative,
 * evicting only on commit, means a failed write can leave a populated cache
 * built from the very rows the transaction was reading.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@CacheEvict(cacheNames = {
    CommerceConfigurationCaches.WEBSITES,
    CommerceConfigurationCaches.MARKETS,
    CommerceConfigurationCaches.CONFIGURATION,
}, allEntries = true)
public @interface EvictsCommerceConfiguration {
}
