package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Catalogue change announcements.
 *
 * <p>Anything holding a projection of the catalogue — a search index, a feed, a
 * recommender — goes stale silently, and the failure surfaces as a merchandiser
 * insisting a product is live when nobody can find it. These tests pin the two
 * properties that prevent that: the announcement commits with the change, and
 * one logical edit produces one announcement.
 */
class CatalogEventsIT extends AbstractIntegrationTest {

    @Autowired ProductPublishingService publishing;
    @Autowired AttributeService attributes;
    @Autowired CategoryService categories;
    @Autowired MediaService media;
    @Autowired MediaUploadService mediaUpload;
    @Autowired ProductReferenceService references;
    @Autowired OutboxEventRepository outbox;
    @Autowired TransactionTemplate tx;
    @Autowired com.fashion.commerce.shared.outbox.OutboxEventProcessor processor;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.catalog.domain.CatalogEvents catalogEvents;

    UUID storeId, product;

    @BeforeEach
    void style() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        fixtures.variant(product, "KURTA-001-M");
        categories.create("kurtas");
        fixtures.attribute("fabric", "ENUM", false, "cotton", "linen");
        fixtures.attribute("occasion", "ENUM", true, "festive", "everyday");
    }

    private List<Map<String, Object>> events(String type) {
        return jdbc.queryForList("""
            SELECT event_type, aggregate_type, aggregate_id,
                   payload ->> 'productCode' AS product_code,
                   payload ->> 'storeCode'   AS store_code,
                   payload ->> 'reasons'     AS reasons
              FROM outbox_event
             WHERE event_type = ? ORDER BY created_at
            """, type);
    }

    // ------------------------------------------------------------ publishing

    @Test
    @DisplayName("publishing announces the product and the store it went live in")
    void publish_announces() {
        tx.executeWithoutResult(s -> publishing.publish("KURTA-001", "IN-WEB"));

        assertThat(events("ProductPublished")).singleElement().satisfies(e -> {
            assertThat(e).containsEntry("aggregate_type", "PRODUCT");
            assertThat(e).containsEntry("aggregate_id", product);
            assertThat(e).containsEntry("product_code", "KURTA-001");
            // The store is named because visibility is per store — a content
            // edit is not, which is why ProductChanged deliberately omits it.
            assertThat(e).containsEntry("store_code", "IN-WEB");
        });
    }

    @Test
    @DisplayName("unpublishing announces a removal, not a change")
    void unpublish_announces_removal() {
        tx.executeWithoutResult(s -> publishing.publish("KURTA-001", "IN-WEB"));
        tx.executeWithoutResult(s -> publishing.unpublish("KURTA-001", "IN-WEB"));

        // Its own event because the consumer must delete. A re-read would find a
        // perfectly healthy ACTIVE product and leave it in the index.
        assertThat(events("ProductUnpublished")).hasSize(1);
    }

    @Test
    @DisplayName("unpublishing something that was never published announces nothing")
    void unpublish_of_nothing_is_silent() {
        tx.executeWithoutResult(s -> publishing.unpublish("KURTA-001", "IN-WEB"));

        // Otherwise a consumer deletes an index entry that never existed, and
        // every no-op in a bulk job becomes work downstream.
        assertThat(events("ProductUnpublished")).isEmpty();
    }

    // ----------------------------------------------------------- coalescing

    @Test
    @DisplayName("one transaction produces one announcement however many fields changed")
    void one_edit_one_event() {
        tx.executeWithoutResult(s -> {
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("cotton"));
            attributes.addValue("KURTA-001", "occasion", AttributeValue.option("festive"));
            attributes.addValue("KURTA-001", "occasion", AttributeValue.option("everyday"));
            categories.assignProduct("KURTA-001", "kurtas");
        });

        // Four mutations, one logical edit. Emitting per mutation would put four
        // rows in the outbox and cause four reindexes of the same product — which
        // at import scale is the difference between 50k and 300k events.
        assertThat(events("ProductChanged")).singleElement()
            .satisfies(e -> assertThat(e).containsEntry("product_code", "KURTA-001"));
    }

    @Test
    @DisplayName("the announcement says what changed")
    void reasons_are_merged() {
        tx.executeWithoutResult(s -> {
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("cotton"));
            categories.assignProduct("KURTA-001", "kurtas");
        });

        // Costs nothing and turns "why did this reindex forty times" from an
        // investigation into a query.
        assertThat(events("ProductChanged")).singleElement()
            .satisfies(e -> assertThat((String) e.get("reasons"))
                .contains("attributes").contains("categories"));
    }

    @Test
    @DisplayName("separate edits are separate announcements")
    void separate_transactions_separate_events() {
        tx.executeWithoutResult(s ->
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("cotton")));
        tx.executeWithoutResult(s ->
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("linen")));

        // The batch must not survive its transaction; if it did, the second edit
        // would be swallowed and the projection would keep the first value.
        assertThat(events("ProductChanged")).hasSize(2);
    }

    @Test
    @DisplayName("two products edited together get one announcement each")
    void events_are_per_product() {
        UUID other = fixtures.product("SAREE-001");
        fixtures.variant(other, "SAREE-001-M");

        tx.executeWithoutResult(s -> {
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("cotton"));
            attributes.setValue("SAREE-001", "fabric", AttributeValue.option("linen"));
        });

        assertThat(events("ProductChanged")).hasSize(2)
            .extracting(e -> e.get("product_code"))
            .containsExactlyInAnyOrder("KURTA-001", "SAREE-001");
    }

    // --------------------------------------------------------- atomicity

    @Test
    @DisplayName("a rolled-back edit announces nothing")
    void rollback_announces_nothing() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("cotton"));
            // Rejected: 'velvet' is not an option on this attribute.
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("velvet"));
        })).isInstanceOf(RuntimeException.class);

        // The entire point of the outbox. A consumer must never learn of a change
        // that did not happen.
        assertThat(events("ProductChanged")).isEmpty();
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM product_attribute_value WHERE product_id = ?",
            Integer.class, product)).isZero();
    }

    @Test
    @DisplayName("a failed publish announces nothing")
    void failed_publish_announces_nothing() {
        // Mandatory attribute missing, so validation refuses the publish.
        UUID fabric = jdbc.queryForObject(
            "SELECT id FROM attribute_definition WHERE code = 'fabric'", UUID.class);
        categories.assignProduct("KURTA-001", "kurtas");
        fixtures.categoryAttribute(fixtures.categoryId("kurtas"), fabric, true);

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            publishing.publish("KURTA-001", "IN-WEB")))
            .isInstanceOf(RuntimeException.class);

        assertThat(events("ProductPublished")).isEmpty();
    }

    @Test
    @DisplayName("announcing outside a transaction is refused, not silently dropped")
    void no_transaction_is_an_error() {
        // Exercised directly rather than through a service, because every write
        // method is already @Transactional and so cannot reach this. The guard
        // is for the next caller — a scheduled job or a bulk importer that
        // reaches for the emitter without opening a transaction first. An
        // announcement written outside one would be durable independently of the
        // change it describes, which is the exact divergence the outbox exists
        // to prevent, and it would fail silently.
        assertThatThrownBy(() -> catalogEvents.changed(product, "KURTA-001", "attributes"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("inside a transaction");
    }

    @Test
    @DisplayName("media and references announce too")
    void other_edits_announce() {
        UUID target = fixtures.product("PALAZZO-001");
        fixtures.variant(target, "PALAZZO-001-M");

        tx.executeWithoutResult(s -> {
            var uploaded = mediaUpload.upload("kurta.svg", "image/svg+xml", "<svg></svg>".getBytes());
            media.attachToProduct("KURTA-001", null, uploaded.mediaId(), "GALLERY", 0);
            references.link("KURTA-001", "PALAZZO-001", "COMPLETE_THE_LOOK", 0);
        });

        assertThat(events("ProductChanged")).singleElement()
            .satisfies(e -> assertThat((String) e.get("reasons"))
                .contains("media").contains("references"));
    }

    // ------------------------------------------------------- before a consumer

    @Test
    @DisplayName("with no indexer deployed the events retire instead of backing up")
    void unconsumed_events_do_not_accumulate() {
        tx.executeWithoutResult(s -> publishing.publish("KURTA-001", "IN-WEB"));

        UUID eventId = jdbc.queryForObject(
            "SELECT id FROM outbox_event WHERE event_type = 'ProductPublished'", UUID.class);

        assertThat(processor.processOne(eventId))
            .as("nothing consumes catalogue events yet, and that must not wedge the queue")
            .isTrue();

        // Retired, not retried: an event with no handler would otherwise fail and
        // back off forever, and the outbox would grow without bound long before
        // anyone deployed a search index.
        assertThat(jdbc.queryForObject(
            "SELECT processed_at IS NOT NULL FROM outbox_event WHERE id = ?", Boolean.class, eventId))
            .isTrue();
        assertThat(jdbc.queryForObject(
            "SELECT attempts FROM outbox_event WHERE id = ?", Integer.class, eventId)).isZero();
    }

    @Test
    @DisplayName("processed events are retained, so an indexer can replay them")
    void processed_events_are_retained() {
        tx.executeWithoutResult(s -> publishing.publish("KURTA-001", "IN-WEB"));
        UUID eventId = jdbc.queryForObject(
            "SELECT id FROM outbox_event WHERE event_type = 'ProductPublished'", UUID.class);
        processor.processOne(eventId);

        // Clearing processed_at is how an operator replays history into a newly
        // deployed consumer. The row surviving is what makes that possible.
        jdbc.update("UPDATE outbox_event SET processed_at = NULL WHERE id = ?", eventId);

        assertThat(jdbc.queryForObject("""
            SELECT payload ->> 'productCode' FROM outbox_event WHERE id = ?
            """, String.class, eventId)).isEqualTo("KURTA-001");
    }
}
