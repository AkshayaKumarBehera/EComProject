package com.fashion.commerce.search.api;

import java.util.List;
import java.util.UUID;

/**
 * The search port.
 *
 * <p>One interface, three engines: PostgreSQL by default, or an OpenSearch or
 * Elasticsearch cluster when {@code commerce.search.engine} selects one (see
 * docs/SEARCH_ENGINES.md). Callers never learn which is behind it, which is
 * the whole point — the engine is a deployment decision, not an architectural
 * one — and the same integration suite runs against all three to keep it so.
 */
public interface ProductSearchService {

    SearchResult search(SearchQuery query);

    /**
     * Typeahead suggestions for a partial term.
     *
     * <p>Prefix matches first, then trigram-close ones. A shopper three letters
     * into "chik" wants "Chikankari" before anything merely similar, and ranking
     * purely by similarity buries the obvious answer under near-misses.
     *
     * @param max how many to return; a dropdown that scrolls is a dropdown
     *            nobody reads
     */
    List<Suggestion> suggest(UUID storeId, String term, int max);

    /**
     * One typeahead entry. {@code hits} is how many products it would find.
     *
     * <p>{@code imageUrl} is one representative product's photo, not the
     * phrase's own — a phrase like a brand or category name has no image of
     * its own to show, so the dropdown borrows the most-rated product behind
     * it. Null only when nothing indexed behind the phrase carries an image.
     */
    record Suggestion(String value, long hits, String imageUrl) {}
}
