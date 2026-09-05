package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * Published cross-module contract. Other modules depend on THIS, never on the
 * JPA entity — which is what keeps the module boundary real and lets the
 * persistence model change without rippling outward.
 *
 * <p>{@code name} is the localized display name, falling back to the code when a
 * translation is missing. Carrying it here means callers stop inventing their
 * own fallback, which is how a wishlist ends up showing "KURTA-CHIK-001".
 */
public record ProductSummary(UUID id, String code, String name, String status, String gender) {}
