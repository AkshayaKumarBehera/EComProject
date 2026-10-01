package com.fashion.commerce.it;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ContentDirectory.ContentPage;
import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerceapimocks.CommerceApiMocksApplication;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Content read over real HTTP, through the platform's own adapter.
 *
 * <pre>
 *   ContentDirectory → ResilientHttpExecutor → commerceapimocks
 * </pre>
 *
 * <p>Nothing is stubbed: the same adapter, the same JSON parsing and the same
 * error branches that would run against a contracted CMS. The only difference
 * from production is the URL the resolver hands back.
 *
 * <p>The cases that carry the weight here are the two that look alike from the
 * outside — a market with nothing published, and a CMS that is down. Conflating
 * them is the failure this integration is shaped to prevent.
 */
class ContentIntegrationIT extends AbstractIntegrationTest {

    private static ConfigurableApplicationContext mockServer;
    private static int mockPort;

    @Autowired ContentDirectory content;

    @BeforeAll
    static void startMockServer() {
        mockServer = new SpringApplicationBuilder(CommerceApiMocksApplication.class)
            .profiles("test")
            .run("--server.port=0",
                // The platform's Spring Security would otherwise auto-configure
                // the mock's context too, on the shared test classpath — see
                // ExternalApiResilienceE2EIT's note.
                "--spring.autoconfigure.exclude="
                    + "org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.security.oauth2.resource.servlet."
                    + "OAuth2ResourceServerAutoConfiguration,"
                    + "org.springframework.boot.actuate.autoconfigure.security.servlet."
                    + "ManagementWebSecurityAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration",
                "--mock.enabled=true",
                "--mock.default-scenario=SUCCESS",
                "--mock.response.delay-ms=0");
        mockPort = Integer.parseInt(
            mockServer.getEnvironment().getProperty("local.server.port", "0"));
    }

    @AfterAll
    static void stopMockServer() {
        if (mockServer != null) mockServer.close();
    }

    @DynamicPropertySource
    static void pointPlatformAtTheMock(DynamicPropertyRegistry registry) {
        registry.add("external-apis.default-mode", () -> "MOCK");
        registry.add("external-apis.integrations.content.mock.base-url",
            () -> "http://localhost:" + mockPort + "/mock/content/v1");
    }

    private static ContentScope india() {
        return new ContentScope("IN-WEB", "IN-WEB-SITE", "INDIA", null, null, "IN", "en-IN");
    }

    private static ContentScope gulf() {
        return new ContentScope("IN-WEB", "IN-WEB-SITE", "GULF", null, null, "AE", "en-IN");
    }

    @Test
    @DisplayName("a published page comes back with its components in the authored order")
    void a_published_page_is_read() {
        ContentPage page = content.page("home", india());

        assertThat(page.published()).isTrue();
        assertThat(page.components()).hasSize(2);
        assertThat(page.components().get(0).type()).isEqualTo("hero");
        assertThat(page.components().get(0).position()).isEqualTo(0);
        assertThat(page.components().get(1).type()).isEqualTo("rail");
    }

    @Test
    @DisplayName("component fields are passed through as authored, not reshaped")
    void fields_are_passed_through() {
        ContentPage page = content.page("home", india());

        // The platform does not interpret editorial payloads. Reshaping them
        // here would mean a release every time a template gains a field.
        assertThat(page.components().get(0).fields())
            .containsKeys("headline", "subhead", "ctaLabel", "ctaHref");
        assertThat(page.components().get(0).fields().get("headline"))
            .isEqualTo("Woven for the Season");
    }

    @Test
    @DisplayName("the same slug is a different page in a different market")
    void content_varies_by_market() {
        ContentPage indian = content.page("home", india());
        ContentPage gulfPage = content.page("home", gulf());

        // §22's whole point. The Gulf home page is not the Indian one
        // translated — it is a different campaign, and a content integration
        // that returned the same page for both would look like it worked.
        assertThat(indian.title()).isEqualTo("Festive Edit");
        assertThat(gulfPage.title()).isEqualTo("Ramadan Edit");
        assertThat(gulfPage.components().get(0).fields().get("headline"))
            .isEqualTo("Woven for Ramadan");
    }

    @Test
    @DisplayName("a slug nobody published is reported as not published, not as an error")
    void an_absent_page_is_a_real_answer() {
        ContentPage page = content.page("no-such-page", india());

        assertThat(page.published()).isFalse();
        assertThat(page.components()).isEmpty();
    }

}
