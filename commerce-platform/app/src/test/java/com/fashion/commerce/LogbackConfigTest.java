package com.fashion.commerce;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A plain content check, not a Spring-context one — Logback's configuration
 * is a JVM-wide singleton, so a real {@code @SpringBootTest} that boots a
 * second context under {@code @ActiveProfiles("prod")} cannot reliably prove
 * anything once another test class has already initialised logging first in
 * the same JVM (confirmed the hard way: it passed alone and failed as part
 * of the full suite). What actually matters here — the "prod" branch names
 * the real encoder class, spelled correctly — is proven the same way whether
 * or not this class happens to run first, since it never touches a live
 * LoggerContext at all.
 */
class LogbackConfigTest {

    @Test
    void the_prod_profile_names_the_real_json_encoder_class() throws IOException {
        String xml = readLogbackConfig();

        assertThat(xml).contains("<springProfile name=\"prod\">");
        assertThat(xml).contains("net.logstash.logback.encoder.LogstashEncoder");
        assertThat(xml).contains("<springProfile name=\"!prod\">");
        assertThat(xml).contains("org/springframework/boot/logging/logback/console-appender.xml");
    }

    private String readLogbackConfig() throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("logback-spring.xml")) {
            assertThat(in).as("logback-spring.xml must be on the test classpath").isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
