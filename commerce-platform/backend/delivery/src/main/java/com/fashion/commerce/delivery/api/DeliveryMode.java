package com.fashion.commerce.delivery.api;

import java.math.BigDecimal;

/**
 * A shipping method a store offers, with the cheapest rung of its cost ladder.
 *
 * <p>Previously {@code CheckoutOptionsService.StoreDeliveryMode}, which put the
 * definition of a delivery method inside the checkout that happens to display
 * it — and forced the delivery repository to import a checkout type to return
 * its own rows.
 *
 * <p>{@code fromCost} is the lowest cost on the ladder, not the cost for any
 * particular order: what a given cart pays depends on its subtotal, and only the
 * quoting call knows that.
 */
public record DeliveryMode(String code, String name, String description,
                           BigDecimal fromCost, String currency, int leadTimeDays) {}
