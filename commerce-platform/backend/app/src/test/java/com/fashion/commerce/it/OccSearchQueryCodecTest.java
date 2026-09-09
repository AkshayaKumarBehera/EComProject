package com.fashion.commerce.it;

import com.fashion.commerce.occ.OccSearchQueryCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The OCC serialized query format.
 *
 * <p>A pure unit test, because this codec is the entire contract between an OCC
 * client and this platform. The client never composes a query itself — it
 * follows strings the server puts on every facet value and breadcrumb — so an
 * encoding mistake does not throw. The links simply stop narrowing anything,
 * which is the kind of failure that reaches production.
 */
class OccSearchQueryCodecTest {

    @Test
    @DisplayName("a full query round-trips unchanged")
    void round_trip() {
        String query = "kurta:price-asc:fabric:cotton:occasion:festive";

        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse(query);

        assertThat(parsed.freeText()).isEqualTo("kurta");
        assertThat(parsed.sort()).isEqualTo("price-asc");
        assertThat(parsed.facets()).containsExactly(
            Map.entry("fabric", "cotton"), Map.entry("occasion", "festive"));
        assertThat(parsed.serialize()).isEqualTo(query);
    }

    @Test
    @DisplayName("an empty query is a browse of everything")
    void empty_query() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse(null);

        assertThat(parsed.freeText()).isEmpty();
        assertThat(parsed.facets()).isEmpty();
        assertThat(parsed.serialize()).isEqualTo(":");
    }

    @Test
    @DisplayName("a trailing empty sort is preserved, not read as part of the text")
    void trailing_empty_sort() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse("shirt:");

        // Splitting without keeping trailing empties would make this a search for
        // "shirt:" — which matches nothing, on every facet-free search.
        assertThat(parsed.freeText()).isEqualTo("shirt");
        assertThat(parsed.sort()).isEmpty();
    }

    @Test
    @DisplayName("a facet-only query has no free text")
    void facets_without_text() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse("::fabric:cotton");

        assertThat(parsed.freeText()).isEmpty();
        assertThat(parsed.facets()).containsExactly(Map.entry("fabric", "cotton"));
    }

    @Test
    @DisplayName("a dangling key with no value is dropped rather than failing the search")
    void malformed_pair_is_ignored() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse("kurta::fabric:cotton:occasion");

        // Hand-edited URLs happen. Losing the incomplete pair beats returning an
        // error page for a search that was otherwise perfectly good.
        assertThat(parsed.facets()).containsExactly(Map.entry("fabric", "cotton"));
    }

    @Test
    @DisplayName("toggling adds a value that is not selected")
    void toggle_adds() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse("kurta:relevance");

        assertThat(parsed.toggled("fabric", "cotton"))
            .isEqualTo("kurta:relevance:fabric:cotton");
    }

    @Test
    @DisplayName("toggling removes a value that is already selected")
    void toggle_removes() {
        OccSearchQueryCodec parsed =
            OccSearchQueryCodec.parse("kurta:relevance:fabric:cotton:fabric:silk");

        // The same link both applies and clears a filter — which is what lets a
        // client render one checkbox per value and nothing else.
        assertThat(parsed.toggled("fabric", "cotton"))
            .isEqualTo("kurta:relevance:fabric:silk");
    }

    @Test
    @DisplayName("several values of one facet coexist and are OR-ed")
    void multi_select() {
        OccSearchQueryCodec parsed =
            OccSearchQueryCodec.parse("::fabric:cotton:fabric:linen:occasion:festive");

        assertThat(parsed.asFilters())
            .containsEntry("fabric", java.util.Set.of("cotton", "linen"))
            .containsEntry("occasion", java.util.Set.of("festive"));
    }

    @Test
    @DisplayName("removing one value leaves the rest of the query intact")
    void remove_one() {
        OccSearchQueryCodec parsed =
            OccSearchQueryCodec.parse("kurta:price-asc:fabric:cotton:occasion:festive");

        assertThat(parsed.without("fabric", "cotton"))
            .isEqualTo("kurta:price-asc:occasion:festive");
    }

    @Test
    @DisplayName("changing the sort keeps the text and the facets")
    void change_sort() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse("kurta:relevance:fabric:cotton");

        assertThat(parsed.withSort("price-desc").serialize())
            .isEqualTo("kurta:price-desc:fabric:cotton");
    }

    @Test
    @DisplayName("a facet value containing a colon is never emitted")
    void colon_in_value_is_never_emitted() {
        OccSearchQueryCodec parsed = OccSearchQueryCodec.parse("kurta:relevance");

        // Emitting it would shift every pair after it the moment the client sent
        // the query back. The guard is here rather than at parse time, where a
        // corrupt query is genuinely indistinguishable from a valid longer one.
        String emitted = parsed.toggled("fabric", "co:tton");

        assertThat(emitted).isEqualTo("kurta:relevance");
        assertThat(OccSearchQueryCodec.parse(emitted).facets()).isEmpty();
    }

    @Test
    @DisplayName("a colon in free text is stripped so the query still reads back")
    void colon_in_free_text_is_stripped() {
        OccSearchQueryCodec parsed = new OccSearchQueryCodec("size: large", "relevance",
            java.util.List.of());

        // Free text is a value rather than a delimiter, so it is cleaned instead
        // of dropped — losing the whole search would be worse than losing a colon.
        assertThat(OccSearchQueryCodec.parse(parsed.serialize()).freeText())
            .isEqualTo("size large");
    }
}
