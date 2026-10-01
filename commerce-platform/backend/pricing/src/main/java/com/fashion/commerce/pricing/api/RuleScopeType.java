package com.fashion.commerce.pricing.api;

/**
 * Whose deal a rule expresses, narrowest first.
 *
 * <p>Declaration order is the precedence order and {@link #specificity()} reads
 * it, so adding a scope in the right place is all it takes to rank it. Keeping
 * the two in one place stops the list and the ranking drifting apart, which is
 * the failure that makes a pricing engine untrustworthy.
 *
 * <p>ORGANIZATION_GROUP is not a table. The organization hierarchy already has
 * {@code parent_id} and a materialized path, so a group is simply an ancestor
 * organization — and an existing customer's place in it needs no new data.
 */
public enum RuleScopeType {
    CUSTOMER,
    CONTRACT,
    ORGANIZATION,
    ORGANIZATION_GROUP,
    CUSTOMER_GROUP,
    MARKET,
    GLOBAL;

    /** Higher is narrower, so ranking can use the same direction as everything else. */
    public int specificity() {
        return (values().length - ordinal()) * 100;
    }

    public boolean requiresScopeId() { return this != GLOBAL; }
}
