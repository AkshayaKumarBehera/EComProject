package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Coupon administration, and — the test that actually matters — proof that a
 * coupon created and linked through this admin surface goes on to discount a
 * real cart, the same way {@code OccPromotionIT}'s raw-JDBC fixtures do.
 */
@AutoConfigureMockMvc
class CouponAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired CartService carts;
    @Autowired PriceRowRepository prices;
    @Autowired com.fashion.commerce.promotion.api.VoucherService voucherService;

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

    private String createPublishedPromotion(String marketingToken, String code) throws Exception {
        Map<String, Object> details = Map.of("name", code, "priority", 500, "excludeFromDisplay", false,
            "storeIds", List.of(), "mechanic", Map.of("amountOff", 200));
        mvc.perform(as(post("/admin/v1/promotions"), marketingToken, Map.of("code", code, "details", details)))
            .andExpect(status().isOk());
        mvc.perform(post("/admin/v1/promotions/" + code + "/publish")
                .header("Authorization", "Bearer " + marketingToken))
            .andExpect(status().isOk());
        return code;
    }

    @Test
    @DisplayName("a merchandiser creates a coupon linked to a promotion")
    void merchandiser_creates_and_links_a_coupon() throws Exception {
        String marketing = token("mkt-c1@example.com", StaffRoles.MARKETING_MANAGER);
        String merch = token("merch-c1@example.com", StaffRoles.MERCHANDISER);
        String promotionCode = createPublishedPromotion(marketing, "COUPON-PROMO-1");

        Map<String, Object> details = Map.of("name", "Welcome coupon", "active", true,
            "maxRedemptionsPerCustomer", 1, "promotionCodes", List.of(promotionCode));
        mvc.perform(as(post("/admin/v1/coupons"), merch, Map.of("code", "WELCOME10", "details", details)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("WELCOME10"))
            .andExpect(jsonPath("$.couponType").value("SINGLE_CODE"))
            .andExpect(jsonPath("$.promotionCodes[0]").value(promotionCode));
    }

    @Test
    @DisplayName("linking a coupon to an unknown promotion is refused")
    void unknown_promotion_code_is_refused() throws Exception {
        String merch = token("merch-c2@example.com", StaffRoles.MERCHANDISER);
        Map<String, Object> details = Map.of("name", "x", "active", true, "promotionCodes", List.of("NO-SUCH-PROMO"));
        mvc.perform(as(post("/admin/v1/coupons"), merch, Map.of("code", "BAD-LINK", "details", details)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a duplicate coupon code is refused")
    void duplicate_coupon_code_is_refused() throws Exception {
        String merch = token("merch-c3@example.com", StaffRoles.MERCHANDISER);
        Map<String, Object> details = Map.of("name", "x", "active", true, "promotionCodes", List.of());
        mvc.perform(as(post("/admin/v1/coupons"), merch, Map.of("code", "DUP-C", "details", details)))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/coupons"), merch, Map.of("code", "DUP-C", "details", details)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("customer service has no access to coupons")
    void customer_service_is_excluded() throws Exception {
        String support = token("support-c1@example.com", StaffRoles.CUSTOMER_SERVICE);
        Map<String, Object> details = Map.of("name", "x", "active", true, "promotionCodes", List.of());
        mvc.perform(as(post("/admin/v1/coupons"), support, Map.of("code", "CS-C", "details", details)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a coupon created and activated through this admin surface actually discounts a real cart")
    void coupon_created_through_admin_discounts_a_real_cart() throws Exception {
        UUID storeId = fixtures.store("IN-WEB-COUPON");
        UUID kurta = fixtures.product("KURTA-COUPON-1");
        UUID variant = fixtures.variant(kurta, "KURTA-COUPON-1-S");
        jdbc.update("UPDATE product SET status='ACTIVE' WHERE id=?", kurta);
        jdbc.update("UPDATE product_variant SET status='ACTIVE' WHERE id=?", variant);
        tx.executeWithoutResult(s -> prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1000"))));

        UUID customerId = jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES ('coupon-buyer@example.com','9800000099','Buyer','ACTIVE',true) RETURNING id
            """, UUID.class);

        String marketing = token("mkt-c4@example.com", StaffRoles.MARKETING_MANAGER);
        String merch = token("merch-c4@example.com", StaffRoles.MERCHANDISER);
        String promotionCode = createPublishedPromotion(marketing, "COUPON-PROMO-2");
        promotionStore(promotionCode, storeId);

        Map<String, Object> couponDetails = Map.of("name", "Flat 200", "active", true,
            "maxRedemptionsPerCustomer", 1, "promotionCodes", List.of(promotionCode));
        mvc.perform(as(post("/admin/v1/coupons"), merch, Map.of("code", "FLAT200", "details", couponDetails)))
            .andExpect(status().isOk());

        CartView cart = tx.execute(s -> carts.createFor(storeId, "INR", "en-IN", customerId));
        tx.executeWithoutResult(s -> carts.addEntry(cart.id(), variant, 1));

        var voucherView = tx.execute(s -> voucherService.apply(
            cart.id(), storeId, customerId, "FLAT200", new BigDecimal("1000")));
        assertThat(voucherView.appliedValue()).isEqualByComparingTo("200");

        var discount = voucherService.discountFor(cart.id(), storeId, new BigDecimal("1000"), BigDecimal.ZERO);
        assertThat(discount.amount()).isEqualByComparingTo("200");
    }

    private void promotionStore(String promotionCode, UUID storeId) {
        jdbc.update("""
            INSERT INTO promotion_store (promotion_id, store_id)
            SELECT id, ? FROM promotion WHERE code = ?
            ON CONFLICT DO NOTHING
            """, storeId, promotionCode);
    }
}
