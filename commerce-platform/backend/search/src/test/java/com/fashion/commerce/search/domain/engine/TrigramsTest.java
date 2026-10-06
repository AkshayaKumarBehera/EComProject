package com.fashion.commerce.search.domain.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/** The Java similarity must agree with pg_trgm, or typeahead ranks differ by engine. */
class TrigramsTest {

    @Test
    @DisplayName("matches pg_trgm's documented example: similarity('word', 'two words')")
    void documented_example() {
        // PostgreSQL docs, F.33 pg_trgm: SELECT similarity('word', 'two words') → 0.36363637
        assertThat(Trigrams.similarity("word", "two words")).isCloseTo(0.36363637, within(1e-6));
    }

    @Test
    @DisplayName("is case-insensitive and splits on punctuation, as pg_trgm does")
    void normalises_like_postgres() {
        assertThat(Trigrams.similarity("Chikankari", "chikankari")).isEqualTo(1.0);
        assertThat(Trigrams.of("a-b")).isEqualTo(Trigrams.of("a b"));
    }

    @Test
    @DisplayName("an engine name that is not one is refused at startup")
    void engine_names() {
        assertThat(SearchEngineKind.from(null)).isEqualTo(SearchEngineKind.POSTGRES);
        assertThat(SearchEngineKind.from("OpenSearch")).isEqualTo(SearchEngineKind.OPENSEARCH);
        assertThat(SearchEngineKind.from("elasticsearch").isCluster()).isTrue();
        assertThatThrownBy(() -> SearchEngineKind.from("solr"))
            .hasMessageContaining("postgres, opensearch or elasticsearch");
    }
}
