package com.fashion.commerce.search.domain;

import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.shared.outbox.OutboxEventHandler;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * Registers one handler per catalogue event.
 *
 * <p>They all do the same thing — re-read the product and rewrite its document —
 * because to an index every catalogue change means only "this is stale". The
 * events deliberately carry an identifier and a reason rather than the new
 * state, which is what makes re-reading idempotent and order-insensitive; an
 * at-least-once outbox with no cross-aggregate ordering needs both.
 *
 * <p>{@code ProductUnpublished} is the exception: it deletes rather than
 * re-reads, because a re-read would find a perfectly healthy ACTIVE product and
 * leave it findable in a store that no longer sells it.
 */
@Configuration
class SearchIndexingHandlers {

    private static UUID uuid(ObjectMapper json, OutboxEvent event, String field) {
        try {
            return UUID.fromString(json.readTree(event.getPayload()).path(field).asText());
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Unreadable catalogue event payload", e);
        }
    }

    private static OutboxEventHandler reindexOn(String eventType, SearchIndexService index,
                                                ObjectMapper json) {
        return new OutboxEventHandler() {
            @Override public String eventType() { return eventType; }
            @Override public void handle(OutboxEvent event) {
                index.reindex(uuid(json, event, "productId"));
            }
        };
    }

    @Bean OutboxEventHandler reindexOnProductChanged(SearchIndexService i, ObjectMapper j) {
        return reindexOn("ProductChanged", i, j);
    }

    @Bean OutboxEventHandler reindexOnProductPublished(SearchIndexService i, ObjectMapper j) {
        return reindexOn("ProductPublished", i, j);
    }

    @Bean OutboxEventHandler reindexOnPriceChanged(SearchIndexService i, ObjectMapper j) {
        return reindexOn("PriceChanged", i, j);
    }

    @Bean OutboxEventHandler reindexOnStockChanged(SearchIndexService i, ObjectMapper j) {
        return reindexOn("StockChanged", i, j);
    }

    @Bean
    OutboxEventHandler removeOnProductUnpublished(SearchIndexService index, ObjectMapper json) {
        return new OutboxEventHandler() {
            @Override public String eventType() { return "ProductUnpublished"; }
            @Override public void handle(OutboxEvent event) {
                index.remove(uuid(json, event, "productId"), uuid(json, event, "storeId"));
            }
        };
    }
}
