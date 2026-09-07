package com.fashion.commerce.it;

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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Three read-only reports over data the platform already writes for other
 * reasons — see {@code ReportsAdminController} for why this is deliberately
 * not a general reporting engine.
 */
@AutoConfigureMockMvc
class ReportsAdminIT extends AbstractIntegrationTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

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
        return jdbc.queryForObject("""
            INSERT INTO customer_order (order_number, store_id, guest_email, currency, locale, status,
                                        ship_recipient_name, ship_phone, ship_line1, ship_city, ship_state,
                                        ship_postal_code, delivery_mode_code, subtotal, grand_total, placed_at)
            VALUES (?, ?, 'report-test@example.com', 'INR', 'en-IN', ?, 'Test Buyer', '9999999999',
                    '1 Test Road', 'Bengaluru', 'Karnataka', '560001', 'STANDARD', ?, ?, ?)
            RETURNING id
            """, UUID.class, "RPT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            storeId, status, grandTotal, grandTotal, Timestamp.from(placedAt));
    }

    private void entry(UUID orderId, String sku, String productName, int quantity, BigDecimal lineTotal) {
        jdbc.update("""
            INSERT INTO order_entry (order_id, sku, product_name, quantity, base_unit_price, line_total)
            VALUES (?, ?, ?, ?, ?, ?)
            """, orderId, sku, productName, quantity,
            lineTotal.divide(BigDecimal.valueOf(quantity)), lineTotal);
    }

    @Test
    @DisplayName("the sales report buckets by IST calendar day and excludes cancelled orders")
    void sales_report_buckets_by_day() throws Exception {
        UUID storeId = fixtures.store("IN-RPT-1");
        LocalDate today = LocalDate.now(IST);
        Instant todayNoon = today.atTime(12, 0).atZone(IST).toInstant();
        Instant yesterdayNoon = today.minusDays(1).atTime(12, 0).atZone(IST).toInstant();

        order(storeId, "PLACED", todayNoon, new BigDecimal("1000"));
        order(storeId, "CANCELLED", todayNoon, new BigDecimal("5000"));
        order(storeId, "CONFIRMED", yesterdayNoon, new BigDecimal("300"));

        String admin = token("admin-rpt1@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/reports/sales")
                .param("from", today.minusDays(1).toString()).param("to", today.toString())
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalOrders").value(2))
            .andExpect(jsonPath("$.totalRevenue").value(1300.0))
            .andExpect(jsonPath("$.days.length()").value(2));
    }

    @Test
    @DisplayName("best sellers ranks by quantity and excludes cancelled orders")
    void best_sellers_ranks_by_quantity() throws Exception {
        UUID storeId = fixtures.store("IN-RPT-2");
        Instant now = Instant.now();
        UUID orderA = order(storeId, "DELIVERED", now, new BigDecimal("2000"));
        entry(orderA, "RPT-SKU-A", "Report Kurta", 5, new BigDecimal("2000"));
        UUID orderB = order(storeId, "DELIVERED", now, new BigDecimal("300"));
        entry(orderB, "RPT-SKU-B", "Report Saree", 1, new BigDecimal("300"));
        UUID orderC = order(storeId, "CANCELLED", now, new BigDecimal("9000"));
        entry(orderC, "RPT-SKU-A", "Report Kurta", 50, new BigDecimal("9000"));

        String admin = token("admin-rpt2@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/reports/best-sellers")
                .param("from", LocalDate.now(IST).minusDays(1).toString())
                .param("to", LocalDate.now(IST).plusDays(1).toString())
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].sku").value("RPT-SKU-A"))
            .andExpect(jsonPath("$[0].quantitySold").value(5))
            .andExpect(jsonPath("$[1].sku").value("RPT-SKU-B"));
    }

    @Test
    @DisplayName("coupon redemptions are counted per coupon in the window")
    void coupon_redemptions_are_counted() throws Exception {
        String marketing = token("mkt-rpt1@example.com", StaffRoles.MARKETING_MANAGER);
        java.util.Map<String, Object> details = java.util.Map.of("name", "Report promo", "priority", 500,
            "excludeFromDisplay", false, "storeIds", java.util.List.of(), "mechanic", java.util.Map.of("amountOff", 50));
        mvc.perform(as(post("/admin/v1/promotions"), marketing,
                java.util.Map.of("code", "RPT-PROMO", "details", details)))
            .andExpect(status().isOk());
        mvc.perform(post("/admin/v1/promotions/RPT-PROMO/publish").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk());

        String merch = token("merch-rpt1@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/coupons"), merch, java.util.Map.of("code", "RPTCODE", "details",
                java.util.Map.of("name", "Report coupon", "active", true, "promotionCodes", java.util.List.of("RPT-PROMO")))))
            .andExpect(status().isOk());

        UUID storeId = fixtures.store("IN-RPT-3");
        UUID orderId = order(storeId, "DELIVERED", Instant.now(), new BigDecimal("500"));
        UUID couponId = jdbc.queryForObject("SELECT id FROM coupon WHERE code = 'RPTCODE'", UUID.class);
        jdbc.update("""
            INSERT INTO coupon_redemption (coupon_id, coupon_code, order_id, redeemed_at)
            VALUES (?, 'RPTCODE', ?, now())
            """, couponId, orderId);

        String admin = token("admin-rpt3@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/reports/coupon-redemptions")
                .param("from", LocalDate.now(IST).minusDays(1).toString())
                .param("to", LocalDate.now(IST).plusDays(1).toString())
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.couponCode=='RPTCODE')].promotionCode").value("RPT-PROMO"))
            .andExpect(jsonPath("$[?(@.couponCode=='RPTCODE')].redemptions").value(1));
    }

    @Test
    @DisplayName("an inventory operator has no access to reports")
    void inventory_is_excluded() throws Exception {
        String inv = token("inv-rpt1@example.com", StaffRoles.INVENTORY);
        LocalDate today = LocalDate.now(IST);
        mvc.perform(get("/admin/v1/reports/sales").param("from", today.toString()).param("to", today.toString())
                .header("Authorization", "Bearer " + inv))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a report viewer can read every report but nothing else")
    void report_viewer_can_read_reports() throws Exception {
        String viewer = token("viewer-rpt1@example.com", StaffRoles.REPORT_VIEWER);
        LocalDate today = LocalDate.now(IST);
        mvc.perform(get("/admin/v1/reports/sales").param("from", today.toString()).param("to", today.toString())
                .header("Authorization", "Bearer " + viewer))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/v1/orders").header("Authorization", "Bearer " + viewer))
            .andExpect(status().isForbidden());
    }
}
