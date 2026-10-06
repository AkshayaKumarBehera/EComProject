package com.fashion.commerce.search.domain.engine;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * PostgreSQL's {@code pg_trgm} similarity, in Java.
 *
 * <p>Typeahead ranks prefix matches first and then by closeness. PostgreSQL
 * computes closeness with {@code similarity()}; the cluster has no equivalent,
 * so the candidates it returns are ranked here with the same arithmetic — or
 * the dropdown would order differently depending on the engine.
 *
 * <p>pg_trgm's rules: lower-case; split on anything that is not a letter or
 * digit; pad each word with two spaces before and one after; take every
 * three-character window. Similarity is shared trigrams over all trigrams.
 */
final class Trigrams {

    private Trigrams() {}

    static double similarity(String a, String b) {
        Set<String> left = of(a);
        Set<String> right = of(b);
        if (left.isEmpty() && right.isEmpty()) return 0;
        Set<String> shared = new HashSet<>(left);
        shared.retainAll(right);
        Set<String> all = new HashSet<>(left);
        all.addAll(right);
        return (double) shared.size() / all.size();
    }

    static Set<String> of(String text) {
        Set<String> grams = new HashSet<>();
        if (text == null) return grams;
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (word.isEmpty()) continue;
            String padded = "  " + word + " ";
            for (int i = 0; i + 3 <= padded.length(); i++) grams.add(padded.substring(i, i + 3));
        }
        return grams;
    }
}
