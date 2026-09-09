package com.fashion.commerce.user.api;

/** Address create/update payload, validated before it reaches the domain. */
public record AddressCommand(String label, String recipientName, String phone,
                             String line1, String line2, String landmark,
                             String city, String state, String postalCode) {

    public AddressCommand {
        require(recipientName, "recipientName");
        require(phone, "phone");
        require(line1, "line1");
        require(city, "city");
        require(state, "state");
        require(postalCode, "postalCode");
        // Indian PIN codes are exactly six digits and never start with zero.
        if (!postalCode.matches("^[1-9][0-9]{5}$")) {
            throw new IllegalArgumentException("postalCode must be a valid 6-digit PIN code");
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
