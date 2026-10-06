package com.fashion.commerce.it;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Real PostgreSQL, real Flyway. Testing price resolution or reservation
 * concurrency against H2 or a mock would prove nothing — both behaviours
 * depend on the database's actual semantics.
 */
@SpringBootTest
@Testcontainers
public abstract class AbstractIntegrationTest {

    // max_connections raised from PostgreSQL's default of 100. Spring's context
    // cache keeps one application context per distinct property set, and each
    // holds its own Hikari pool (10 connections, all kept open). With around
    // ten contexts alive the suite sat a few connections under the limit, so
    // adding one more test context made unrelated tests fail with "too many
    // clients already" while loading — nothing to do with what they test.
    static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("commerce").withUsername("commerce").withPassword("commerce")
            .withCommand("postgres", "-c", "max_connections=400");

    static { POSTGRES.start(); }   // shared across all ITs; ryuk reaps it

    /**
     * Computed exactly once — a {@code DynamicPropertyRegistry} supplier can
     * be invoked more than once as the environment resolves it, and a lambda
     * that called {@code Files.createTempDirectory} directly would silently
     * hand out a different, empty directory on a later call than whichever
     * one actually received an upload's bytes. Also the single source of
     * truth for any subclass (see {@code MerchandisingApiIT}) that needs to
     * inspect the real files landing here — a subclass must never declare
     * its own competing {@code @DynamicPropertySource} for this same key.
     */
    protected static final Path MEDIA_STORAGE_DIR = createTempMediaDir();

    private static Path createTempMediaDir() {
        try {
            return Files.createTempDirectory("commerce-media-it");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);

        // Added rather than replacing application.yml: a test resource of the same
        // name shadows the main one entirely, which silently drops every other
        // property in it — including the JWT secret the identity module needs.
        // Effectively disables the scheduled poller; tests call drain() explicitly
        // so their assertions describe a cycle instead of racing a background thread.
        registry.add("commerce.outbox.poll-interval", () -> 3_600_000);
        registry.add("commerce.outbox.initial-delay", () -> 3_600_000);

        // application.yml's own default is the exact literal UserProperties now
        // refuses to boot with — deliberately, so a real deployment cannot run on
        // it unnoticed. Tests get their own distinct dev-only value instead of
        // tripping that guard on every context load.
        registry.add("commerce.user.jwt-secret", () -> "test-only-secret-do-not-use-in-production-32c");

        // The cap itself (300) stays at its real, configured value — shrinking
        // the window instead of raising the cap is what keeps this honest.
        // Every IT class shares one Spring context and therefore one
        // RateLimitFilter instance, and MockMvc's default caller has no
        // X-Forwarded-For, so every test that never sets one collapses onto the
        // same bucket as every other. A real minute-long window would let that
        // shared bucket's count drift up across the whole suite's runtime and
        // eventually 429 an unrelated test — RateLimitFilterIT itself proved
        // this the first time this suite ran with the real default. A window
        // this short means only calls that are genuinely back-to-back (like
        // that test's own deliberate burst) ever land together — two seconds
        // is short enough for that and long enough that a tight, in-process
        // loop of MockMvc calls reliably finishes inside a single window.
        registry.add("commerce.rate-limit.window", () -> "2s");

        // A real, harmless temp directory rather than the working-directory-relative
        // default (./media-storage) — the media module's own upload path is exercised
        // for real here (see CatalogEventsIT), and tests must not write into the
        // checked-out repository.
        registry.add("media.storage.local.root-directory", MEDIA_STORAGE_DIR::toString);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CacheManager caches;

    protected TestFixtures fixtures;

    @BeforeEach
    void resetFixtures() {
        fixtures = new TestFixtures(jdbc);
        fixtures.reset();
        evictCaches();
    }

    /**
     * Drops every cache, because {@link TestFixtures#reset()} has just deleted
     * the rows they were built from.
     *
     * <p>Caches are not transactional and know nothing about a truncated table:
     * left alone, one test's cached market list is served to the next, which
     * then resolves a WebsiteMarket id whose row no longer exists. That is not a
     * quirk of the test harness — it is the same property that makes an
     * out-of-band change to these tables invisible until the TTL expires, which
     * is why {@code CommerceConfigurationCaches} has one.
     *
     * <p>Also call this directly after changing configuration with raw SQL
     * mid-test. The store module's own services evict on every write; a bare
     * {@code UPDATE website SET status = …} deliberately does not.
     */
    protected void evictCaches() {
        for (String name : caches.getCacheNames()) {
            var cache = caches.getCache(name);
            if (cache != null) cache.clear();
        }
    }
}
