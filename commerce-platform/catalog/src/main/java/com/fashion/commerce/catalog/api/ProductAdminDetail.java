package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * Everything a product edit form needs to pre-fill itself with — unlike
 * {@link ProductSummary}, which every listing tile and cart line also pays
 * for, this is read by exactly one caller: the admin edit screen opening one
 * product at a time.
 */
public record ProductAdminDetail(UUID id, String code, String status, String name,
                                 String summary, String description,
                                 String gender, String ageGroup, boolean returnable) {}
