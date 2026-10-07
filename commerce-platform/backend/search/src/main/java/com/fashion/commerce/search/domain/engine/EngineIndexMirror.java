package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fashion.commerce.search.domain.SearchIndexMirror;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Mirrors index writes into the cluster.
 *
 * <p>Creates the index on first use if it is missing — and if it had to,
 * flags a rebuild, because an index created mid-stream holds only the products
 * that happened to be written since, and a search over it would quietly miss
 * the rest of the catalogue. {@link SearchEngineBootstrap} acts on the flag.
 */
public class EngineIndexMirror implements SearchIndexMirror {

    private final SearchEngineClient client;
    private final ObjectMapper json;
    private final AtomicBoolean indexReady = new AtomicBoolean();
    private final AtomicBoolean rebuildNeeded = new AtomicBoolean();

    public EngineIndexMirror(SearchEngineClient client, ObjectMapper json) {
        this.client = client;
        this.json = json;
    }

    @Override
    public void write(List<MirroredDocument> documents) {
        if (documents.isEmpty()) return;
        ready();
        client.bulk(EngineDocuments.bulkIndex(json, client.settings().indexName(), documents));
    }

    @Override
    public void delete(UUID productId, UUID storeId) {
        ready();
        client.bulk(EngineDocuments.bulkDelete(json, client.settings().indexName(), storeId, productId));
    }

    @Override
    public void deleteAll(UUID productId) {
        ready();
        ObjectNode query = json.createObjectNode();
        query.putObject("term").put("productId", productId.toString());
        client.deleteByQuery(query);
    }

    /** Ensures the index exists. Returns true when it was created by this call. */
    boolean ensureIndex() {
        boolean created = client.ensureIndex();
        indexReady.set(true);
        if (created) rebuildNeeded.set(true);
        return created;
    }

    /** True once, after an index was created that the catalogue must be rebuilt into. */
    boolean takeRebuildNeeded() {
        return rebuildNeeded.getAndSet(false);
    }

    private void ready() {
        if (!indexReady.get()) ensureIndex();
    }
}
