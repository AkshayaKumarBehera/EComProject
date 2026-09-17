package com.fashion.commerce.delivery.api;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One shipping choice priced for the cart it was quoted against.
 *
 * <p>{@code amountToFreeShipping} is carried because "add ₹120 more for free
 * delivery" is one of the few genuinely useful nudges in a checkout, and it can
 * only be computed where the ladder is known.
 *
 * <p>{@code baseCost} is what this mode charges before any threshold applies.
 * It exists so the storefront can strike it through — "<s>₹99</s> FREE" is only
 * honest if ₹99 is a price this mode actually charges, and the storefront has
 * no way to know that from {@code cost} alone once the discount has been
 * applied to zero.
 */
public record DeliveryOption(String code, BigDecimal cost, boolean free,
                             BigDecimal amountToFreeShipping,
                             BigDecimal baseCost, int leadTimeDays,
                             LocalDate estimatedDelivery) {}
