package com.fashion.commerce.it;

import com.fashion.commerce.sales.api.CartService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * A handful of real, cross-module counts on one screen — see
 * {@code DashboardService} for why this exists and what it deliberately is
 * not (a reporting engine).
 */
@AutoConfigureMockMvc
class DashboardAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired CartService carts;

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, "correct-horse-battery", "Test", "Op", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, "correct-horse-battery"));
        return tokens.accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    private UUID order(UUID storeId, String status, Instant placedAt, BigDecimal grandTotal) {
        return order(storeId, status, placedAt, grandTotal, "INR");
    }

    private UUID order(UUID storeId, String status, Instant placedAt, BigDecimal grandTotal,
                       String currency) {
        return jdbc.queryForObject("""
            INSERT INTO customer_order (order_number, store_id, guest_email, currency, locale, status,
                                        ship_recipient_name, ship_phone, ship_line1, ship_city, ship_state,
                                        ship_postal_code, delivery_mode_code, subtotal, grand_total, placed_at)
            VALUES (?, ?, 'dash-test@example.com', ?, 'en-IN', ?, 'Test Buyer', '9999999999',
                    '1 Test Road', 'Bengaluru', 'Karnataka', '560001', 'STANDARD', ?, ?, ?)
            RETURNING id
            """, UUID.class, "DASH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            storeId, currency, status, grandTotal, grandTotal, Timestamp.from(placedAt));
    }

    @Test
    @DisplayName("today's and this week's order stats exclude cancelled orders and orders outside the window")
    void order_windows_are_correct() throws Exception {
        UUID storeId = fixtures.store("IN-DASH-1");
        Instant now = Instant.now();
        order(storeId, "PLACED", now, new BigDecimal("1000"));
        order(storeId, "CANCELLED", now, new BigDecimal("9999"));
        order(storeId, "CONFIRMED", now.minus(3, ChronoUnit.DAYS), new BigDecimal("500"));
        order(storeId, "COMPLETED", now.minus(10, ChronoUnit.DAYS), new BigDecimal("777"));

        String admin = token("admin-dash1@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.today.orderCount").value(1))
            .andExpect(jsonPath("$.today.revenue[0].currency").value("INR"))
            .andExpect(jsonPath("$.today.revenue[0].revenue").value(1000))
            .andExpect(jsonPath("$.last7Days.orderCount").value(2))
            .andExpect(jsonPath("$.last7Days.revenue[0].revenue").value(1500));
    }

    @Test
    @DisplayName("revenue in two currencies is reported as two figures, never one total")
    void revenue_is_not_summed_across_currencies() throws Exception {
        UUID storeId = fixtures.store("IN-DASH-FX");
        Instant now = Instant.now();
        order(storeId, "PLACED", now, new BigDecimal("2999"), "INR");
        order(storeId, "PLACED", now, new BigDecimal("36"), "USD");

        String admin = token("admin-dashfx@example.com", StaffRoles.ADMIN);
        // 2999 + 36 = 3035 is not an amount of anything, and whichever symbol
        // went in front of it would state a price nobody was charged.
        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.today.orderCount").value(2))
            .andExpect(jsonPath("$.today.revenue.length()").value(2))
            // Ordered by revenue descending, so the biggest line reads first.
            .andExpect(jsonPath("$.today.revenue[0].currency").value("INR"))
            .andExpect(jsonPath("$.today.revenue[0].revenue").value(2999))
            .andExpect(jsonPath("$.today.revenue[1].currency").value("USD"))
            .andExpect(jsonPath("$.today.revenue[1].revenue").value(36));
    }

    @Test
    @DisplayName("orders awaiting fulfilment counts only processes still in flight")
    void awaiting_fulfilment_excludes_terminal_states() throws Exception {
        UUID storeId = fixtures.store("IN-DASH-2");
        UUID orderA = order(storeId, "PLACED", Instant.now(), new BigDecimal("100"));
        UUID orderB = order(storeId, "SHIPPED", Instant.now(), new BigDecimal("100"));
        jdbc.update("""
            INSERT INTO fulfilment_process (order_id, process_code, current_state)
            VALUES (?, 'default', 'ALLOCATED')
            """, orderA);
        jdbc.update("""
            INSERT INTO fulfilment_process (order_id, process_code, current_state)
            VALUES (?, 'default', 'SHIPPED')
            """, orderB);

        String admin = token("admin-dash2@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ordersAwaitingFulfilment").value(1));
    }

    @Test
    @DisplayName("returns and low-stock alerts are counted correctly")
    void returns_and_low_stock_are_counted() throws Exception {
        UUID storeId = fixtures.store("IN-DASH-3");
        UUID orderId = order(storeId, "DELIVERED", Instant.now(), new BigDecimal("100"));
        jdbc.update("""
            INSERT INTO return_request (order_id, code, status, reason)
            VALUES (?, 'RET-DASH-1', 'RECEIVED', 'SIZE_ISSUE')
            """, orderId);
        jdbc.update("""
            INSERT INTO return_request (order_id, code, status, reason)
            VALUES (?, 'RET-DASH-2', 'REFUNDED', 'SIZE_ISSUE')
            """, orderId);

        UUID product = fixtures.product("DASH-PROD-1");
        UUID variant = fixtures.variant(product, "DASH-PROD-1-S");
        UUID warehouse = fixtures.warehouse("DASH-WH-1");
        jdbc.update("""
            INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand, quantity_reserved, safety_stock)
            VALUES (?, ?, 5, 0, 10)
            """, variant, warehouse);

        String admin = token("admin-dash3@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.returnsAwaitingInspection").value(1))
            .andExpect(jsonPath("$.lowStockAlerts").value(1));
    }

    @Test
    @DisplayName("active promotions, coupons and abandoned carts are counted")
    void promotions_coupons_and_carts_are_counted() throws Exception {
        UUID storeId = fixtures.store("IN-DASH-4");

        String marketing = token("mkt-dash1@example.com", StaffRoles.MARKETING_MANAGER);
        Map<String, Object> details = Map.of("name", "Dash promo", "priority", 500,
            "excludeFromDisplay", false, "storeIds", List.of(), "mechanic", Map.of("amountOff", 50));
        mvc.perform(as(post("/admin/v1/promotions"), marketing, Map.of("code", "DASH-PROMO", "details", details)))
            .andExpect(status().isOk());
        mvc.perform(post("/admin/v1/promotions/DASH-PROMO/publish").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk());

        String merch = token("merch-dash1@example.com", StaffRoles.MERCHANDISER);
        Map<String, Object> couponDetails = Map.of("name", "Dash coupon", "active", true,
            "promotionCodes", List.of("DASH-PROMO"));
        mvc.perform(as(post("/admin/v1/coupons"), merch, Map.of("code", "DASHCODE", "details", couponDetails)))
            .andExpect(status().isOk());

        var stale = carts.create(storeId, "INR", "en-IN");
        jdbc.update("UPDATE cart SET updated_at = now() - interval '2 days' WHERE id = ?", stale.id());

        String admin = token("admin-dash4@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activePromotions").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.activeCoupons").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.abandonedCarts").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("the dashboard requires a signed-in operator, but no specific role")
    void requires_authentication_but_no_specific_role() throws Exception {
        mvc.perform(get("/admin/v1/dashboard")).andExpect(status().isUnauthorized());

        String inv = token("inv-dash1@example.com", StaffRoles.INVENTORY);
        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + inv))
            .andExpect(status().isOk());
    }
}
