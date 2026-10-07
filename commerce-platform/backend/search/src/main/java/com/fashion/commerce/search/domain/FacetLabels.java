package com.fashion.commerce.search.domain;

import com.fashion.commerce.catalog.api.AttributeLabels;
import com.fashion.commerce.search.api.Facets;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns raw facet counts into the facet rail, the same way for every engine.
 *
 * <p>Labels, ordering and the "a facet every result shares narrows nothing"
 * rule live here rather than in each engine, so switching engines cannot
 * change what a shopper sees beside the results.
 */
@Component
public class FacetLabels {

    /**
     * Display names for the virtual facets — size, colour, category and
     * collection. None of these has an {@code attribute_definition} row (they
     * are Tier-1 axes and structural groupings, not merchandiser-owned EAV
     * attributes), so there is no translation row to find.
     */
    private static final Map<String, String> VIRTUAL_FACET_LABELS = Map.of(
        "sizes", "Size", "colors", "Colour", "categories", "Category", "collections", "Collection");

    /** One facet value as an engine counted it. {@code label} only for zipped facets. */
    public record Count(String optionCode, long count, String label) {}

    private final AttributeLabels labels;

    FacetLabels(AttributeLabels labels) { this.labels = labels; }

    /**
     * @param codes the facetable attributes present in the result, in rail order
     * @param counts each facet's counts, computed with that facet's own selection excluded
     */
    public List<Facets> assemble(List<String> codes, Function<String, List<Count>> counts,
                                 Function<String, Set<String>> selected) {
        Map<String, String> attributeLabels = labels.attributeLabels(null);
        Map<String, String> optionLabels = labels.optionLabels(null);

        return codes.stream()
            .map(code -> {
                Set<String> chosen = selected.apply(code);
                List<Facets.Value> values = counts.apply(code).stream()
                    .map(c -> new Facets.Value(c.optionCode(),
                        // A zipped facet (category, collection) already
                        // carries its own label; everything else falls
                        // back to the translation table, then the raw code.
                        c.label() != null ? c.label()
                            : optionLabels.getOrDefault(code + "/" + c.optionCode(), c.optionCode()),
                        c.count(), chosen.contains(c.optionCode())))
                    .toList();
                String name = VIRTUAL_FACET_LABELS.getOrDefault(code,
                    attributeLabels.getOrDefault(code, code));
                return new Facets(code, name, values);
            })
            // A facet every result shares narrows nothing: ticking it changes
            // the list not at all.
            .filter(facet -> facet.values().size() > 1)
            .toList();
    }
}
