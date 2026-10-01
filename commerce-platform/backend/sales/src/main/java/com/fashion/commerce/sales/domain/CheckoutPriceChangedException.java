package com.fashion.commerce.sales.domain;

import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Stops order placement after committing the freshly calculated cart snapshot.
 * It is deliberately narrower than BusinessException so other placement
 * failures continue to roll the entire transaction back.
 */
final class CheckoutPriceChangedException extends BusinessException {
    CheckoutPriceChangedException(String message, Map<String, Object> properties) {
        super("checkout.price_changed", HttpStatus.CONFLICT, message, properties);
    }
}
