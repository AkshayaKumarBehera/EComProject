package com.fashion.commerce.catalog.api;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A typed attribute value.
 *
 * <p>The EAV table stores one nullable column per type with a CHECK that exactly
 * one is populated. A sealed hierarchy makes that same constraint unrepresentable
 * in Java rather than merely checked — you cannot construct a value that is both
 * a number and a date, so the only place type errors can arise is the boundary
 * between the declared {@code data_type} and the value supplied, which is exactly
 * where {@code DefaultAttributeService} validates.
 */
public sealed interface AttributeValue {

    record Text(String value) implements AttributeValue {}
    record Number(BigDecimal value) implements AttributeValue {}
    record Flag(boolean value) implements AttributeValue {}
    record Date(LocalDate value) implements AttributeValue {}

    /** ENUM-typed: references an {@code attribute_option} by its code. */
    record Option(String optionCode) implements AttributeValue {}

    static AttributeValue text(String v)   { return new Text(v); }
    static AttributeValue number(String v) { return new Number(new BigDecimal(v)); }
    static AttributeValue flag(boolean v)  { return new Flag(v); }
    static AttributeValue option(String v) { return new Option(v); }
}
