package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-2 parity: the delivery threshold ladder and cash-on-delivery policy.
 *
 * <p>Free-shipping thresholds are the second value boundary in this system, and
 * they behave differently from the first. The ₹1,000 GST boundary is exclusive —
 * an item priced at exactly ₹1,000 takes the lower rate. A free-shipping
 * threshold is inclusive: "free delivery on orders of ₹999 and above" includes
 * ₹999. One is statutory, the other is a marketing promise, and encoding both
 * the same way would break one of them.
 */
class DeliveryAndCodIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired CheckoutOptionsService options;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        fixtures.paymentRoute(storeId);
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("500"))));

        // standard: ₹99 below ₹999, free from ₹999 upward
        ladder("standard", "0", "99");
        ladder("standard", "999", "0");
        // express is never free
        ladder("express", "0", "199");

        jdbc.update("""
            UPDATE store SET cod_enabled = true, cod_surcharge = 49,
                             cod_max_order_value = 5000 WHERE id = ?
            """, storeId);
    }

    private void ladder(String modeCode, String minOrderValue, String cost) {
        jdbc.update("INSERT INTO delivery_mode (code) VALUES (?) ON CONFLICT (code) DO NOTHING",
            modeCode);
        jdbc.update("""
            INSERT INTO delivery_cost (delivery_mode_id, store_id, currency, min_order_value, cost)
            SELECT id, ?, 'INR', CAST(? AS numeric), CAST(? AS numeric)
              FROM delivery_mode WHERE code = ?
            """, storeId, minOrderValue, cost, modeCode);
    }

    private CartView cartOf(int quantity) {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, quantity);
        return carts.setDeliveryMode(cart.id(), "standard");
    }

    // -------------------------------------------------------------- ladder

    @Test
    @DisplayName("below the threshold, delivery is charged and added to the total")
    void below_threshold_pays() {
        CartView cart = cartOf(1);              // ₹500

        assertThat(cart.deliveryCost()).isEqualByComparingTo("99");
        assertThat(cart.grandTotal())
            .as("delivery IS additional, unlike GST which is already inside the price")
            .isEqualByComparingTo("599");
    }

    @Test
    @DisplayName("exactly at the threshold, delivery is free")
    void at_threshold_is_free() {
        // 2 × ₹500 = ₹1000... use a price that lands exactly on 999 instead
        tx.executeWithoutResult(s -> {
            jdbc.update("DELETE FROM price_row WHERE variant_id = ?", variant);
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("999")));
        });
        CartView cart = cartOf(1);              // exactly ₹999

        assertThat(cart.deliveryCost())
            .as("'₹999 and above' includes ₹999 — this boundary is inclusive")
            .isEqualByComparingTo("0");
        assertThat(cart.grandTotal()).isEqualByComparingTo("999");
    }

    @Test
    @DisplayName("above the threshold, delivery is free")
    void above_threshold_is_free() {
        CartView cart = cartOf(3);              // ₹1500

        assertThat(cart.deliveryCost()).isEqualByComparingTo("0");
        assertThat(cart.grandTotal()).isEqualByComparingTo("1500");
    }

    @Test
    @DisplayName("removing an item can drop the cart back below the threshold")
    void ladder_is_re_evaluated_downward() {
        CartView cart = cartOf(3);
        assertThat(cart.deliveryCost()).isEqualByComparingTo("0");

        cart = carts.updateQuantity(cart.id(), variant, 1);   // back to ₹500

        assertThat(cart.deliveryCost())
            .as("a cached delivery cost would silently give away shipping here")
            .isEqualByComparingTo("99");
        assertThat(cart.grandTotal()).isEqualByComparingTo("599");
    }

    @Test
    @DisplayName("each mode has its own ladder")
    void modes_are_independent() {
        CartView cart = cartOf(3);                                   // ₹1500, standard free
        cart = carts.setDeliveryMode(cart.id(), "express");

        assertThat(cart.deliveryCost())
            .as("express has no free rung, so it still charges at ₹1500")
            .isEqualByComparingTo("199");
    }

    @Test
    @DisplayName("options tell the customer how much more to spend for free delivery")
    void reports_distance_to_free_shipping() {
        CartView cart = cartOf(1);                                   // ₹500

        assertThat(options.deliveryOptions(cart.id()))
            .filteredOn(o -> o.code().equals("standard"))
            .singleElement()
            .satisfies(o -> {
                assertThat(o.free()).isFalse();
                assertThat(o.amountToFreeShipping()).isEqualByComparingTo("499");
            });
    }

    @Test
    @DisplayName("a mode the store does not offer is refused")
    void unknown_mode_is_refused() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);

        assertThatThrownBy(() -> carts.setDeliveryMode(cart.id(), "same-day"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not available here");
    }

    // ----------------------------------------------------------------- COD

    @Test
    @DisplayName("COD adds its surcharge to the total")
    void cod_adds_surcharge() {
        CartView cart = cartOf(1);                                   // ₹500 + ₹99 delivery
        cart = carts.setPaymentMethod(cart.id(), "COD");

        assertThat(cart.codSurcharge()).isEqualByComparingTo("49");
        assertThat(cart.grandTotal()).isEqualByComparingTo("648");
    }

    @Test
    @DisplayName("switching back to prepaid removes the surcharge")
    void prepaid_removes_surcharge() {
        CartView cart = cartOf(1);
        carts.setPaymentMethod(cart.id(), "COD");
        cart = carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThat(cart.codSurcharge()).isEqualByComparingTo("0");
        assertThat(cart.grandTotal()).isEqualByComparingTo("599");
    }

    @Test
    @DisplayName("COD is refused above the store's order-value cap")
    void cod_is_capped() {
        CartView cart = cartOf(11);                                  // ₹5500 > ₹5000 cap

        assertThatThrownBy(() -> carts.setPaymentMethod(cart.id(), "COD"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not available above");
    }

    @Test
    @DisplayName("COD is refused outright when the store disables it")
    void cod_can_be_switched_off() {
        jdbc.update("UPDATE store SET cod_enabled = false WHERE id = ?", storeId);
        CartView cart = cartOf(1);

        assertThatThrownBy(() -> carts.setPaymentMethod(cart.id(), "COD"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not offered by this store");
    }

    @Test
    @DisplayName("an unavailable COD option is still listed, with the reason")
    void unavailable_cod_is_explained() {
        CartView cart = cartOf(11);                                  // over the cap

        assertThat(options.paymentOptions(cart.id()))
            .filteredOn(o -> o.method().equals("COD"))
            .singleElement()
            .satisfies(o -> {
                assertThat(o.available()).isFalse();
                assertThat(o.unavailableReason()).contains("not available above");
            });
    }
}
