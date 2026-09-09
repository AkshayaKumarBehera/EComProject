package com.fashion.commerce.sales.api;

import java.math.BigDecimal;

/** A payment choice and what it costs. {@code unavailableReason} is non-null when disabled. */
public record PaymentMethodOption(String method, BigDecimal surcharge,
                                  boolean available, String unavailableReason) {}
