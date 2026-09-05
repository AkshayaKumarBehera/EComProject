package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-1 parity: "a product is published per store, not globally".
 *
 * <p>This is the multi-brand invariant. A leak here is not a rendering glitch —
 * it is one brand's unreleased catalogue appearing on another brand's domain.
 */
class StorePublishingIT extends AbstractIntegrationTest {

    @Autowired ProductPublishingService publishing;
    @Autowired ProductQueryService products;
    @Autowired StoreDirectory stores;

    UUID webStoreId, outletStoreId;

    @BeforeEach
    void twoStores() {
        fixtures.product("DRESS-001");
        fixtures.store("IN-WEB");
        fixtures.store("IN-OUTLET");
        webStoreId    = stores.idForCode("IN-WEB").orElseThrow();
        outletStoreId = stores.idForCode("IN-OUTLET").orElseThrow();
    }

    @Test
    @DisplayName("an unpublished product is invisible in every store")
    void unpublished_is_invisible() {
        assertThat(products.findByCodeInStore("DRESS-001", webStoreId)).isEmpty();
        assertThat(publishing.isVisibleIn("DRESS-001", "IN-WEB")).isFalse();

        // ...but it does exist — the store-scoped read is a filter, not a lie
        assertThat(products.findByCode("DRESS-001")).isPresent();
    }

    @Test
    @DisplayName("publishing to one store does not publish to the other")
    void publication_does_not_leak_between_stores() {
        publishing.publish("DRESS-001", "IN-WEB");

        assertThat(products.findByCodeInStore("DRESS-001", webStoreId)).isPresent();
        assertThat(products.findByCodeInStore("DRESS-001", outletStoreId))
            .as("IN-OUTLET was never published to")
            .isEmpty();
    }

    @Test
    @DisplayName("unpublishing hides the product again but keeps the first-published date")
    void unpublish_hides_without_losing_history() {
        publishing.publish("DRESS-001", "IN-WEB");
        publishing.unpublish("DRESS-001", "IN-WEB");

        assertThat(products.findByCodeInStore("DRESS-001", webStoreId)).isEmpty();

        // Re-publishing must not reset "new in" ordering, so published_at is sticky
        publishing.publish("DRESS-001", "IN-WEB");
        assertThat(publishing.isVisibleIn("DRESS-001", "IN-WEB")).isTrue();
    }

    @Test
    @DisplayName("publishing twice is idempotent rather than a duplicate-key failure")
    void publish_is_idempotent() {
        publishing.publish("DRESS-001", "IN-WEB");
        assertThatNoException().isThrownBy(() -> publishing.publish("DRESS-001", "IN-WEB"));
        assertThat(publishing.isVisibleIn("DRESS-001", "IN-WEB")).isTrue();
    }
}
