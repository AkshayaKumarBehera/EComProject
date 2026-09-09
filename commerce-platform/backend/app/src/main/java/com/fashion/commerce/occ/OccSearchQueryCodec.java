package com.fashion.commerce.occ;

import java.util.*;

/**
 * The OCC serialized query: {@code freeText:sort:key1:value1:key2:value2}.
 *
 * <p>This format is the whole reason an OCC client works without knowing
 * anything about the catalogue. Spartacus never builds a query itself — it
 * follows strings the server hands back on every facet value and every
 * breadcrumb. Get the encoding wrong and faceting fails silently: the links
 * render, they just stop narrowing anything.
 *
 * <p>Colons are the delimiter and are therefore not legal inside a value. That
 * cannot be enforced when parsing — {@code fabric:co:tton:occasion} is
 * indistinguishable from a legitimate two-facet query, and guessing which one it
 * is would corrupt real queries to protect against impossible ones. So the guard
 * sits on the emitting side instead: this codec refuses to produce a query
 * containing a value it could not read back, which means a corrupt string can
 * only ever arrive from outside and never be handed out by us.
 */
public record OccSearchQueryCodec(String freeText, String sort,
                                  List<Map.Entry<String, String>> facets) {

    public OccSearchQueryCodec {
        freeText = freeText == null ? "" : freeText;
        sort = sort == null ? "" : sort;
        facets = facets == null ? List.of() : List.copyOf(facets);
    }

    public static OccSearchQueryCodec parse(String query) {
        if (query == null || query.isBlank()) return new OccSearchQueryCodec("", "", List.of());

        // -1 keeps trailing empties, which matter: "shirt:" is a free-text search
        // with an explicitly empty sort, not a search for "shirt:".
        String[] parts = query.split(":", -1);
        String freeText = parts.length > 0 ? parts[0] : "";
        String sort = parts.length > 1 ? parts[1] : "";

        List<Map.Entry<String, String>> facets = new ArrayList<>();
        // Pairs from index 2. An odd trailing element is a malformed query from a
        // hand-edited URL; ignoring it beats failing the whole search.
        for (int i = 2; i + 1 < parts.length; i += 2) {
            String key = parts[i];
            String value = parts[i + 1];
            if (!key.isBlank() && !value.isBlank()) facets.add(Map.entry(key, value));
        }
        return new OccSearchQueryCodec(freeText, sort, facets);
    }

    /** The canonical string for this state — what {@code currentQuery.query.value} carries. */
    public String serialize() {
        StringBuilder out = new StringBuilder(sanitise(freeText)).append(':').append(sanitise(sort));
        facets.stream()
            .filter(f -> readable(f.getKey()) && readable(f.getValue()))
            .forEach(f -> out.append(':').append(f.getKey()).append(':').append(f.getValue()));
        return out.toString();
    }

    /**
     * Whether a token survives a round trip.
     *
     * <p>A colon in a facet code or option code would shift every pair after it
     * when the client sent the query back, so such a pair is left out entirely
     * rather than emitted and silently mis-parsed one request later.
     */
    private static boolean readable(String token) {
        return token != null && token.indexOf(':') < 0;
    }

    /** Free text is a value, not a delimiter, so a stray colon is simply removed. */
    private static String sanitise(String token) {
        return token.replace(":", "");
    }

    /** The query a client follows to add a facet value — or to remove it if already on. */
    public String toggled(String key, String value) {
        Map.Entry<String, String> entry = Map.entry(key, value);
        List<Map.Entry<String, String>> next = new ArrayList<>(facets);
        if (!next.remove(entry)) next.add(entry);
        return new OccSearchQueryCodec(freeText, sort, next).serialize();
    }

    /** The query with one facet value removed — what a breadcrumb's remove link uses. */
    public String without(String key, String value) {
        List<Map.Entry<String, String>> next = new ArrayList<>(facets);
        next.remove(Map.entry(key, value));
        return new OccSearchQueryCodec(freeText, sort, next).serialize();
    }

    /**
     * The query with this selection and everything applied after it removed.
     *
     * <p>What OOTB calls {@code truncateQuery}. Clients that render the chips as
     * a path rather than as independent tags use it, so clicking the second of
     * four chips drops the last three — {@link #without} would drop only the one
     * clicked and leave a path with a hole in it.
     */
    public String truncatedAt(String key, String value) {
        int at = facets.indexOf(Map.entry(key, value));
        List<Map.Entry<String, String>> kept =
            at < 0 ? new ArrayList<>(facets) : new ArrayList<>(facets.subList(0, at));
        return new OccSearchQueryCodec(freeText, sort, kept).serialize();
    }

    public OccSearchQueryCodec withSort(String newSort) {
        return new OccSearchQueryCodec(freeText, newSort, facets);
    }

    public boolean isSelected(String key, String value) {
        return facets.contains(Map.entry(key, value));
    }

    /** Facet selections grouped by code — several values of one facet are OR-ed. */
    public Map<String, Set<String>> asFilters() {
        Map<String, Set<String>> grouped = new LinkedHashMap<>();
        facets.forEach(f -> grouped.computeIfAbsent(f.getKey(), k -> new LinkedHashSet<>())
            .add(f.getValue()));
        return grouped;
    }
}
