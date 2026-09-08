package com.fashion.commerce.it;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Real PostgreSQL, real Flyway. Testing price resolution or reservation
 * concurrency against H2 or a mock would prove nothing — both behaviours
 * depend on the database's actual semantics.
 */
@SpringBootTest
@Testcontainers
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("commerce").withUsername("commerce").withPassword("commerce");

    static { POSTGRES.start(); }   // shared across all ITs; ryuk reaps it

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
    }

    @Autowired private JdbcTemplate jdbc;

    protected TestFixtures fixtures;

    @BeforeEach
    void resetFixtures() {
        fixtures = new TestFixtures(jdbc);
        fixtures.reset();
    }
}
