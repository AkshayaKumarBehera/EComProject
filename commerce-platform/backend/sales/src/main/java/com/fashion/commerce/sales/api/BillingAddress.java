package com.fashion.commerce.sales.api;

/**
 * Where an order is billed, as it was at placement.
 *
 * <p>Optional on an order: ordinary checkout asks only for a delivery address.
 * Express checkout fills it from the customer's default billing address.
 * {@code state} is the printed name; {@code country} is ISO 3166-1 alpha-2.
 */
public record BillingAddress(String recipientName, String phone, String line1, String line2,
                             String city, String state, String postalCode, String country) {}
