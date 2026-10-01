package com.fashion.commerce.it;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerce.content.api.ContentUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * What happens when the CMS is not there.
 *
 * <p>A separate class because the condition is a property of the whole context:
 * the endpoint is pointed at a port nothing listens on, which is the honest
 * shape of a CMS that is down. The failure then travels the real adapter, the
 * real resilience executor and the real exception mapping — where a test that
 * threw {@link ContentUnavailableException} itself would prove only that the
 * test can throw.
 *
 * <p>Marked {@code @DirtiesContext}: this context exists only to point one
 * integration at a dead port, and Spring would otherwise keep it cached for the
 * rest of the suite alongside every other context — paying for a whole
 * application to prove one failure mode.
 */
@org.springframework.test.annotation.DirtiesContext(
    classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class ContentUnavailableIT extends AbstractIntegrationTest {

    @Autowired ContentDirectory content;

    @DynamicPropertySource
    static void pointAtNothing(DynamicPropertyRegistry registry) {
        registry.add("external-apis.default-mode", () -> "MOCK");
        registry.add("external-apis.integrations.content.mock.base-url",
            () -> "http://localhost:" + deadPort() + "/mock/content/v1");
        // One attempt: the retry policy is not what is under test, and three
        // connection refusals just make the suite slower.
        registry.add("resilience4j.retry.configs.content.max-attempts", () -> "1");
    }

    /**
     * A port that was free a moment ago and has nothing bound to it now.
     *
     * <p>Bound and released rather than hard-coded, so the test cannot collide
     * with whatever else the machine happens to be running.
     */
    private static int deadPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("could not reserve a port", e);
        }
    }

    @Test
    @DisplayName("an unreachable CMS raises rather than returning an empty page")
    void an_outage_is_not_an_empty_page() {
        assertThatThrownBy(() ->
            content.page("home", new ContentScope("IN-WEB", "IN-WEB-SITE", "INDIA", null, null, "IN", "en-IN")))
            .as("an empty page during an outage is indistinguishable from an editor "
                + "publishing nothing, and nobody investigates a market that looks unloved")
            .isInstanceOf(ContentUnavailableException.class);
    }
}
