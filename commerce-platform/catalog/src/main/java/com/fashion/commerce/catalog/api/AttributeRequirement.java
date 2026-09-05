package com.fashion.commerce.catalog.api;

/** One line of a category's attribute template. */
public record AttributeRequirement(String code, String dataType, boolean mandatory, int position) {}
