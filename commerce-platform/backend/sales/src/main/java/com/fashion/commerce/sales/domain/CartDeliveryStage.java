package com.fashion.commerce.sales.domain;

import com.fashion.commerce.delivery.api.DeliveryDirectory;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Quotes delivery against the subtotal the pricing stage produced.
 *
 * <p>After pricing, because the ladder is keyed on order value: removing one item
 * can legitimately push a cart back below a free-shipping threshold, and the
 * quoted cost has to follow. Quoting before pricing would freeze the figure the
 * cart happened to have when the mode was chosen.
 */
@Component
class CartDeliveryStage {

    private final DeliveryDirectory delivery;
    private final JdbcTemplate jdbc;

    CartDeliveryStage(DeliveryDirectory delivery, JdbcTemplate jdbc) {
        this.delivery = delivery;
        this.jdbc = jdbc;
    }

    BigDecimal apply(Cart cart, BigDecimal subtotal) {
        if (cart.getDeliveryModeId() == null) return BigDecimal.ZERO;

        String modeCode = deliveryModeCode(cart.getDeliveryModeId());
        return delivery.applicableRungs(cart.getStoreId(), cart.getCurrency(), subtotal,
                cart.getWebsiteMarketId(), cart.getCountry()).stream()
            .filter(r -> r.modeCode().equals(modeCode))
            .map(DeliveryDirectory.Rung::cost)
            .findFirst()
            // No rung the subtotal reaches means the ladder has no floor row; a
            // missing price must not silently become free shipping.
            .orElseThrow(() -> BusinessException.unprocessable("cart.no_delivery_price",
                "No delivery price is configured for %s at this order value".formatted(modeCode)));
    }

    /**
     * COD is a surcharge on the payment method, not on delivery, but the policy lives with it.
     *
     * <p>Zero when COD no longer applies to this cart — it switched to a currency
     * or country COD is not offered in after choosing it. The surcharge is a
     * home-currency amount and must never be added to a foreign-currency total;
     * placement refuses the order instead, so nothing is charged without it.
     */
    BigDecimal codSurcharge(Cart cart) {
        if (!"COD".equals(cart.getPaymentMethod())) return BigDecimal.ZERO;
        var policy = delivery.codPolicy(cart.getStoreId(), cart.getCurrency(), cart.getCountry());
        return policy.enabled() ? policy.surcharge() : BigDecimal.ZERO;
    }

    private String deliveryModeCode(UUID deliveryModeId) {
        return jdbc.queryForObject("SELECT code FROM delivery_mode WHERE id = ?",
            String.class, deliveryModeId);
    }
}
