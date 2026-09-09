package com.fashion.commerce.catalog.api;

import java.util.Map;

/**
 * Display labels for attributes and their options.
 *
 * <p>Published because anything rendering a facet rail needs them, and the codes
 * alone are not something to put in front of a shopper — {@code craft_work} is
 * not a word. Kept as maps rather than per-code lookups because a facet rail
 * asks for all of them at once.
 */
public interface AttributeLabels {

    /** Attribute code to display name. */
    Map<String, String> attributeLabels(String locale);

    /** {@code attributeCode/optionCode} to display label. */
    Map<String, String> optionLabels(String locale);
}
