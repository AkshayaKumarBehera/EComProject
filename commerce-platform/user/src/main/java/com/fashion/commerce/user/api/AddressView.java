package com.fashion.commerce.user.api;

import java.util.UUID;

public record AddressView(UUID id, String label, String recipientName, String phone,
                          String line1, String line2, String landmark,
                          String city, String state, String postalCode, String country,
                          boolean defaultShipping, boolean defaultBilling) {}
