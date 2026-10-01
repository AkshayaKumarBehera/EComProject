package com.fashion.commerce.pricing.api;

/**
 * How a winning rule treats the rules it beat.
 *
 * <p>The default is {@link #EXCLUSIVE} and that is a commercial decision, not a
 * technical one. A retail price of 100 with a generic B2B rule at -10%, a GOLD
 * rule at -20% and a contract rule at -25% must not quietly become
 * 100 × 0.90 × 0.80 × 0.75 = 54. Each of those was negotiated as "your price",
 * not as a layer, and multiplying them gives away margin nobody agreed to.
 */
public enum StackingPolicy {

    /** The winner applies alone. Everything it outranked is discarded. */
    EXCLUSIVE,

    /**
     * Every applicable rule is evaluated independently and the cheapest result
     * wins. Specificity decides nothing here except which rules were eligible.
     */
    BEST_PRICE,

    /** Applies on top of the winner, in priority order. */
    STACKABLE,

    /** Stacks only with rules naming the same {@code stackingGroup}. */
    STACKABLE_WITHIN_GROUP,

    /**
     * The first rule to match in ranked order wins and evaluation stops — the
     * same outcome as EXCLUSIVE, stated as an explicit choice for configurations
     * that want order to be the rule rather than an accident of it.
     */
    FIRST_MATCH;

    public boolean stacks() {
        return this == STACKABLE || this == STACKABLE_WITHIN_GROUP;
    }
}
