package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Promotions and vouchers. Sections 3.9, 3.24 and 3.30.
 *
 * <p>The property that matters most is that a voucher's discount is recomputed
 * from the current basket rather than remembered from when the code was typed.
 * A voucher that keeps paying out after the cart no longer qualifies is money.
 */
@AutoConfigureMockMvc
class OccPromotionIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired CartService carts;
    @Autowired PriceRowRepository prices;
    @Autowired com.fashion.commerce.user.domain.AccessTokenIssuer accessTokens;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, ananya, small;
    String token;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        ananya = jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES ('ananya@example.com','9800000001','Ananya','ACTIVE',true) RETURNING id
            """, UUID.class);
        token = accessTokens.issueForCustomer(ananya, Set.of("basic"));

        UUID kurta = fixtures.product("KURTA-001");
        small = fixtures.variant(kurta, "KURTA-001-S");
        jdbc.update("UPDATE product SET status='ACTIVE' WHERE id=?", kurta);
        jdbc.update("UPDATE product_variant SET status='ACTIVE' WHERE id=?", small);
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(small, "INR", new BigDecimal("1000"))));
    }

    /** A published, store-scoped promotion with the given rule JSON. */
    private UUID promotion(String code, String name, String conditions, String actions) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO promotion (code, status, conditions, actions, priority)
            VALUES (?, 'PUBLISHED', ?::jsonb, ?::jsonb, 500) RETURNING id
            """, UUID.class, code, conditions, actions);
        jdbc.update("INSERT INTO promotion_store (promotion_id, store_id) VALUES (?,?)",
            id, storeId);
        jdbc.update("""
            INSERT INTO promotion_translation (promotion_id, locale, name, fired_message)
            VALUES (?, 'en-IN', ?, 'You saved on this order')
            """, id, name);
        return id;
    }

    private void coupon(String code, UUID promotionId, Integer maxPerCustomer) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO coupon (code, name, coupon_type, active, max_redemptions_per_customer)
            VALUES (?, ?, 'SINGLE_CODE', true, ?) RETURNING id
            """, UUID.class, code, code, maxPerCustomer);
        jdbc.update("INSERT INTO coupon_promotion (coupon_id, promotion_id) VALUES (?,?)",
            id, promotionId);
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder r) {
        return r.header("Authorization", "Bearer " + token);
    }

    private CartView cartWith(int quantity) {
        CartView cart = tx.execute(s -> carts.createFor(storeId, "INR", "en-IN", ananya));
        tx.executeWithoutResult(s -> carts.addEntry(cart.id(), small, quantity));
        return cart;
    }

    private String at(UUID cartId) {
        return "/occ/v2/IN-WEB/users/current/carts/" + cartId;
    }

    // ----------------------------------------------------- 3.24 / 3.30 reads

    @Test
    @DisplayName("published promotions for this site are listed")
    void list_promotions() throws Exception {
        promotion("DIWALI10", "Diwali 10% off", "[]",
            "[{\"type\":\"PERCENTAGE_OFF_ORDER\",\"percent\":10}]");

        mvc.perform(as(get("/occ/v2/IN-WEB/promotions?type=all")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.promotions.length()").value(1))
            .andExpect(jsonPath("$.promotions[0].code").value("DIWALI10"))
            .andExpect(jsonPath("$.promotions[0].title").value("Diwali 10% off"))
            .andExpect(jsonPath("$.promotions[0].promotionType").value("orderPromotion"));
    }

    @Test
    @DisplayName("a promotion hidden from display is not advertised")
    void excluded_promotion_is_hidden() throws Exception {
        UUID id = promotion("STAFF50", "Staff discount", "[]",
            "[{\"type\":\"PERCENTAGE_OFF_ORDER\",\"percent\":50}]");
        jdbc.update("UPDATE promotion SET exclude_from_display = true WHERE id = ?", id);

        // exclude_from_display exists for promotions that fire but are not
        // public. Listing one on the offers page is the leak it prevents.
        mvc.perform(as(get("/occ/v2/IN-WEB/promotions?type=all")))
            .andExpect(jsonPath("$.promotions.length()").value(0));
    }

    @Test
    @DisplayName("an expired promotion is not listed")
    void expired_promotion() throws Exception {
        UUID id = promotion("OLD", "Last year", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":100}]");
        jdbc.update("UPDATE promotion SET end_at = now() - interval '1 day' WHERE id = ?", id);

        mvc.perform(as(get("/occ/v2/IN-WEB/promotions?type=all")))
            .andExpect(jsonPath("$.promotions.length()").value(0));
    }

    @Test
    @DisplayName("product promotions are honestly empty")
    void product_promotions_empty() throws Exception {
        promotion("DIWALI10", "Diwali", "[]",
            "[{\"type\":\"PERCENTAGE_OFF_ORDER\",\"percent\":10}]");

        // Every action here is order-level. Returning the order list under the
        // product label would be a lie a client would render.
        mvc.perform(as(get("/occ/v2/IN-WEB/promotions?type=product")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.promotions.length()").value(0));
    }

    @Test
    @DisplayName("an unknown promotion type is a 400")
    void bad_type() throws Exception {
        mvc.perform(as(get("/occ/v2/IN-WEB/promotions?type=sideways")))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a promotion is fetched by code")
    void one_promotion() throws Exception {
        promotion("DIWALI10", "Diwali", "[]",
            "[{\"type\":\"PERCENTAGE_OFF_ORDER\",\"percent\":10}]");
        mvc.perform(as(get("/occ/v2/IN-WEB/promotions/DIWALI10")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("DIWALI10"));
        mvc.perform(as(get("/occ/v2/IN-WEB/promotions/NOPE")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a voucher is described by its code")
    void describe_voucher() throws Exception {
        coupon("SAVE200", promotion("P200", "₹200 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);

        mvc.perform(as(get("/occ/v2/IN-WEB/vouchers/SAVE200")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.voucherCode").value("SAVE200"))
            .andExpect(jsonPath("$.valueString").value("₹200 off"));
    }

    // ------------------------------------------------------------ 3.9.5 apply

    @Test
    @DisplayName("a voucher is applied and actually moves the total")
    void apply_voucher() throws Exception {
        coupon("SAVE200", promotion("P200", "₹200 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(1);          // ₹1000

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=SAVE200")))
            .andExpect(status().isOk());

        // The point of the whole exercise: "applied" must mean money off.
        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.subTotal.value").value(1000))
            .andExpect(jsonPath("$.totalDiscounts.value").value(200))
            .andExpect(jsonPath("$.totalPrice.value").value(800));
    }

    @Test
    @DisplayName("a percentage voucher is capped where the promotion says so")
    void percentage_cap() throws Exception {
        coupon("TEN", promotion("P10", "10% up to ₹50", "[]",
            "[{\"type\":\"PERCENTAGE_OFF_ORDER\",\"percent\":10,\"maxDiscount\":50}]"), 1);
        CartView cart = cartWith(1);          // ₹1000, 10% would be ₹100

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=TEN")))
            .andExpect(status().isOk());

        // "10% off, up to ₹50" is the common Indian construction; without the cap
        // a large basket gives away far more than intended.
        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.totalDiscounts.value").value(50));
    }

    @Test
    @DisplayName("a discount never exceeds the basket")
    void discount_cannot_exceed_the_cart() throws Exception {
        coupon("BIG", promotion("PBIG", "₹5000 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":5000}]"), 1);
        CartView cart = cartWith(1);          // ₹1000

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=BIG")))
            .andExpect(status().isOk());

        // Otherwise the grand total goes negative and the shop owes the customer.
        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.totalDiscounts.value").value(1000))
            .andExpect(jsonPath("$.totalPrice.value").value(0));
    }

    @Test
    @DisplayName("a voucher stops discounting when the basket drops below its threshold")
    void discount_is_recomputed_not_remembered() throws Exception {
        coupon("OVER1500", promotion("P1500", "₹200 off over ₹1500",
            "[{\"type\":\"MIN_ORDER_VALUE\",\"amount\":1500}]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(2);          // ₹2000, qualifies

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=OVER1500")))
            .andExpect(status().isOk());
        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.totalDiscounts.value").value(200));

        // Now drop below the threshold. A voucher that keeps paying out here is
        // money walking out of the door.
        tx.executeWithoutResult(s -> carts.updateQuantity(cart.id(), small, 1));

        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.subTotal.value").value(1000))
            .andExpect(jsonPath("$.totalDiscounts.value").value(0))
            .andExpect(jsonPath("$.totalPrice.value").value(1000));
    }

    @Test
    @DisplayName("a basket that does not qualify is told so, not silently discounted nothing")
    void apply_below_threshold() throws Exception {
        coupon("OVER1500", promotion("P1500", "₹200 off over ₹1500",
            "[{\"type\":\"MIN_ORDER_VALUE\",\"amount\":1500}]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(1);          // ₹1000

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=OVER1500")))
            .andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cart_coupon WHERE cart_id=?",
            Integer.class, cart.id())).isZero();
    }

    @Test
    @DisplayName("a promotion this platform cannot evaluate is refused, not faked")
    void unsupported_rule_is_refused() throws Exception {
        coupon("WEIRD", promotion("PWEIRD", "Buy two get one",
            "[]", "[{\"type\":\"BUY_X_GET_Y\",\"x\":2,\"y\":1}]"), 1);
        CartView cart = cartWith(2);

        // Accepting it would show "applied" and take nothing off — which reads
        // as the shop reneging rather than as a limitation.
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=WEIRD")))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("free delivery vouchers zero the delivery cost")
    void free_delivery_voucher() throws Exception {
        jdbc.update("INSERT INTO delivery_mode (code, active, lead_time_days) "
                  + "VALUES ('standard', true, 5) ON CONFLICT (code) DO NOTHING");
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            SELECT ?, id, 'INR', 0, 99 FROM delivery_mode WHERE code='standard'
            ON CONFLICT DO NOTHING
            """, storeId);
        coupon("FREESHIP", promotion("PSHIP", "Free delivery", "[]",
            "[{\"type\":\"FREE_DELIVERY\"}]"), 1);

        CartView cart = cartWith(1);
        tx.executeWithoutResult(s -> carts.setDeliveryMode(cart.id(), "standard"));

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=FREESHIP")))
            .andExpect(status().isOk());

        // Delivery relief comes off a different line from an order discount;
        // folding them together makes the confirmation screen's sums wrong.
        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.deliveryCost.value").value(0))
            .andExpect(jsonPath("$.totalDiscounts.value").value(0))
            .andExpect(jsonPath("$.totalPrice.value").value(1000));
    }

    @Test
    @DisplayName("an unknown code and a wrong-store code look identical")
    void unknown_voucher() throws Exception {
        CartView cart = cartWith(1);
        // Distinguishing them turns this into an oracle for guessing live codes.
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=NOSUCHCODE")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an inactive voucher is refused")
    void inactive_voucher() throws Exception {
        coupon("OFF", promotion("POFF", "Off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":100}]"), 1);
        jdbc.update("UPDATE coupon SET active = false WHERE code = 'OFF'");
        CartView cart = cartWith(1);

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=OFF")))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("an expired voucher is refused")
    void expired_voucher() throws Exception {
        coupon("OLD", promotion("POLD", "Old", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":100}]"), 1);
        jdbc.update("UPDATE coupon SET end_at = now() - interval '1 day' WHERE code = 'OLD'");
        CartView cart = cartWith(1);

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=OLD")))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("the same voucher cannot be stacked on one cart")
    void no_double_apply() throws Exception {
        coupon("SAVE200", promotion("P200", "₹200 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(1);

        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=SAVE200")))
            .andExpect(status().isOk());
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=SAVE200")))
            .andExpect(status().isConflict());

        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.totalDiscounts.value").value(200));
    }

    @Test
    @DisplayName("a voucher already redeemed to its per-customer cap is refused")
    void per_customer_cap() throws Exception {
        coupon("ONCE", promotion("PONCE", "Once", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":100}]"), 1);
        UUID couponId = jdbc.queryForObject("SELECT id FROM coupon WHERE code='ONCE'", UUID.class);
        // coupon_redemption.order_id carries a real FK, so a redemption needs a
        // real order behind it.
        UUID orderId = jdbc.queryForObject("""
            INSERT INTO customer_order (order_number, store_id, customer_id, currency, locale,
                                        ship_recipient_name, ship_phone, ship_line1, ship_city,
                                        ship_state, ship_postal_code, delivery_mode_code,
                                        status, subtotal, grand_total)
            VALUES ('IN-WEB-9001', ?, ?, 'INR', 'en-IN', 'Ananya', '9800000001', '12 Park St',
                    'Kolkata', 'West Bengal', '700016', 'standard', 'CONFIRMED', 1000, 1000)
            RETURNING id
            """, UUID.class, storeId, ananya);
        jdbc.update("""
            INSERT INTO coupon_redemption (coupon_id, coupon_code, order_id, customer_id)
            VALUES (?, 'ONCE', ?, ?)
            """, couponId, orderId, ananya);

        CartView cart = cartWith(1);
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=ONCE")))
            .andExpect(status().isUnprocessableEntity());
    }

    // -------------------------------------------------------- 3.9.6 / 3.9.7

    @Test
    @DisplayName("applied vouchers are listed with what they took off")
    void list_vouchers() throws Exception {
        coupon("SAVE200", promotion("P200", "₹200 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(1);
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=SAVE200")))
            .andExpect(status().isOk());

        mvc.perform(as(get(at(cart.id()) + "/vouchers")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vouchers.length()").value(1))
            .andExpect(jsonPath("$.vouchers[0].voucherCode").value("SAVE200"))
            // Must agree with the cart. "₹0 off" beside a visibly discounted
            // basket is a contradiction a client would render verbatim.
            .andExpect(jsonPath("$.vouchers[0].appliedValue.value").value(200));
    }

    @Test
    @DisplayName("removing a voucher puts the money back")
    void remove_voucher() throws Exception {
        coupon("SAVE200", promotion("P200", "₹200 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(1);
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=SAVE200")))
            .andExpect(status().isOk());

        mvc.perform(as(delete(at(cart.id()) + "/vouchers/SAVE200")))
            .andExpect(status().isOk());

        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.totalDiscounts.value").value(0))
            .andExpect(jsonPath("$.totalPrice.value").value(1000));
    }

    @Test
    @DisplayName("removing a voucher that is not on the cart is a 404")
    void remove_absent_voucher() throws Exception {
        CartView cart = cartWith(1);
        mvc.perform(as(delete(at(cart.id()) + "/vouchers/NOPE")))
            .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------- 3.9.2 / 3.9.3

    @Test
    @DisplayName("the promotions that actually fired are reported")
    void applied_promotions() throws Exception {
        coupon("SAVE200", promotion("P200", "₹200 off", "[]",
            "[{\"type\":\"AMOUNT_OFF_ORDER\",\"amount\":200}]"), 1);
        CartView cart = cartWith(1);
        mvc.perform(as(post(at(cart.id()) + "/vouchers?voucherId=SAVE200")))
            .andExpect(status().isOk());

        mvc.perform(as(get(at(cart.id()) + "/promotions")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.promotions.length()").value(1))
            .andExpect(jsonPath("$.promotions[0].promotion.code").value("P200"))
            .andExpect(jsonPath("$.promotions[0].description").value("You saved on this order"));
    }

    @Test
    @DisplayName("a cart with no vouchers has no applied promotions")
    void no_applied_promotions() throws Exception {
        CartView cart = cartWith(1);
        mvc.perform(as(get(at(cart.id()) + "/promotions")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.promotions.length()").value(0));
    }

    // -------------------------------------------------------- 3.9.1 / 3.9.4

    @Test
    @DisplayName("a customer cannot switch a promotion on for their own cart")
    void enabling_a_promotion_is_refused() throws Exception {
        UUID id = promotion("STAFF50", "Staff discount", "[]",
            "[{\"type\":\"PERCENTAGE_OFF_ORDER\",\"percent\":50}]");
        jdbc.update("UPDATE promotion SET exclude_from_display = true WHERE id = ?", id);
        CartView cart = cartWith(1);

        // The endpoint has no parameter constraining which promotion, and the
        // caller is the customer. Implementing it as written is a self-service
        // discount on any promotion, including ones deliberately not public.
        mvc.perform(as(post(at(cart.id()) + "/promotions?promotionId=STAFF50")))
            .andExpect(status().isForbidden());

        mvc.perform(as(get(at(cart.id()))))
            .andExpect(jsonPath("$.totalDiscounts.value").value(0));
    }

    @Test
    @DisplayName("disabling a promotion is refused for the same reason")
    void disabling_a_promotion_is_refused() throws Exception {
        CartView cart = cartWith(1);
        mvc.perform(as(delete(at(cart.id()) + "/promotions/ANYTHING")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("vouchers and promotions need a token")
    void secured() throws Exception {
        CartView cart = cartWith(1);
        mvc.perform(get(at(cart.id()) + "/vouchers")).andExpect(status().isUnauthorized());
        mvc.perform(get("/occ/v2/IN-WEB/promotions?type=all")).andExpect(status().isUnauthorized());
    }
}
