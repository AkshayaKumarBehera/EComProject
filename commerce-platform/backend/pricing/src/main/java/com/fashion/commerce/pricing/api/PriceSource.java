package com.fashion.commerce.pricing.api;

/** Origin of a published or draft commercial price. Persist enum names. */
public enum PriceSource {
    MANUAL,
    FX_DERIVED,
    ERP,
    IMPORT,
    CONTRACT,
    EXTERNAL
}
