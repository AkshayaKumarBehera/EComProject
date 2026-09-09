package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.UUID;

/**
 * One row of the admin category tree — every category, any status, with
 * every parent named. Unlike {@link CategoryNode} this is not rooted at one
 * category and not ACTIVE-only: a merchandiser managing the hierarchy needs
 * to see a DRAFT or ARCHIVED node to fix it, not just the live tree a
 * shopper would ever reach.
 */
public record CategoryAdminView(UUID id, String code, String name, String description,
                                String status, int position, List<String> parentCodes) {}
