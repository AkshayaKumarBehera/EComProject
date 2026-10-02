package com.fashion.commerce.user.api;

import com.fashion.commerce.shared.geo.AddressRules;

/**
 * Address create/update payload, validated before it reaches the domain.
 *
 * <p>{@code country} is ISO 3166-1 alpha-2 and defaults to {@code IN}, which is
 * what every client sent before addresses abroad could be saved. Indian
 * addresses keep their rules (a 6-digit PIN, a state by name). Elsewhere the
 * country's own postcode and phone formats apply, and {@code state} is the
 * state, province or emirate — required where carriers need it, and checked
 * against the country's list when it has one.
 */
public record AddressCommand(String label, String recipientName, String phone,
                             String line1, String line2, String landmark,
                             String city, String state, String postalCode,
                             String country) {

    /** An Indian address, as every caller sent before {@code country} existed. */
    public AddressCommand(String label, String recipientName, String phone,
                          String line1, String line2, String landmark,
                          String city, String state, String postalCode) {
        this(label, recipientName, phone, line1, line2, landmark, city, state, postalCode, "IN");
    }

    public AddressCommand {
        country = AddressRules.countryOf(country);
        if (!country.matches("^[A-Z]{2}$")) {
            throw new IllegalArgumentException("country must be a 2-letter ISO country code");
        }
        require(recipientName, "recipientName");
        require(phone, "phone");
        require(line1, "line1");
        require(city, "city");
        if (AddressRules.INDIA.equals(country)) {
            require(state, "state");
            require(postalCode, "postalCode");
            // Indian PIN codes are exactly six digits and never start with zero.
            if (!postalCode.matches("^[1-9][0-9]{5}$")) {
                throw new IllegalArgumentException("postalCode must be a valid 6-digit PIN code");
            }
        } else {
            // The same rules an order to this country is held to, so an address
            // that can be saved can also be delivered to.
            AddressRules.validate(country, phone, postalCode, null, state);
            postalCode = postalCode == null ? "" : postalCode.trim();
            state = state == null ? "" : state.trim();
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
