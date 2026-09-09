package com.fashion.commerce.store.api;

/** A Website's lifecycle. Store itself stays a simple active/inactive flag —
 *  this richer lifecycle is deliberately scoped to the new entity rather
 *  than retrofitted onto Store's existing, widely-read boolean. */
public enum WebsiteStatus {
    DRAFT, ACTIVE, INACTIVE, ARCHIVED
}
