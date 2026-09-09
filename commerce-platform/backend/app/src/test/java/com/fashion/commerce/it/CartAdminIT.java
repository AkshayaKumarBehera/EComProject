package com.fashion.commerce.it;

import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;

import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Read-only cart-recovery visibility — see {@code CartDirectory.abandoned}'s
 * own note on why this is deliberately not a cart-management surface.
 */
@AutoConfigureMockMvc
class CartAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired CartService carts;

    static final String PASSWORD = "correct-horse-battery";

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, PASSWORD));
        return tokens.accessToken();
    }

    @Test
    @DisplayName("a stale active cart shows up as abandoned; a fresh one does not")
    void abandoned_carts_lists_only_stale_active_ones() throws Exception {
        UUID storeId = fixtures.store("IN-WEB");

        CartView stale = carts.create(storeId, "INR", "en-IN");
        jdbc.update("UPDATE cart SET updated_at = now() - interval '2 days' WHERE id = ?", stale.id());

        CartView fresh = carts.create(storeId, "INR", "en-IN");

        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(get("/admin/v1/carts/abandoned").param("hours", "24")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.id=='" + stale.id() + "')]").exists())
            .andExpect(jsonPath("$.items[?(@.id=='" + fresh.id() + "')]").doesNotExist());
    }

    @Test
    @DisplayName("support can read abandoned carts too")
    void support_can_read() throws Exception {
        mvc.perform(get("/admin/v1/carts/abandoned")
                .header("Authorization", "Bearer " + token("cs@example.com", StaffRoles.CUSTOMER_SERVICE)))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an inventory operator has no business with carts")
    void inventory_is_excluded() throws Exception {
        mvc.perform(get("/admin/v1/carts/abandoned")
                .header("Authorization", "Bearer " + token("inv@example.com", StaffRoles.INVENTORY)))
            .andExpect(status().isForbidden());
    }
}
