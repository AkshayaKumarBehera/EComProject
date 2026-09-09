package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Looking a shopper up from the back office, and suspending or closing
 * their account — the one area that had no admin surface at all before
 * this (see CustomerAdminService's own note).
 */
@AutoConfigureMockMvc
class CustomerAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, PASSWORD));
        return tokens.accessToken();
    }

    private UUID customer(String email, String phone, String first, String last) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, last_name, status, phone_verified)
            VALUES (?, ?, ?, ?, 'ACTIVE', true) RETURNING id
            """, UUID.class, email, phone, first, last);
    }

    @Test
    @DisplayName("customer service finds a shopper by email and sees their profile")
    void support_finds_a_customer() throws Exception {
        customer("ananya@example.com", "9800000001", "Ananya", "Sen");
        String cs = token("cs@example.com", StaffRoles.CUSTOMER_SERVICE);

        mvc.perform(get("/admin/v1/customers").param("q", "ananya")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].email").value("ananya@example.com"))
            .andExpect(jsonPath("$.items[0].status").value("ACTIVE"));
    }

    @Test
    @DisplayName("the detail screen composes profile, addresses, groups and order history")
    void detail_composes_everything() throws Exception {
        UUID id = customer("ravi@example.com", "9800000002", "Ravi", "Kumar");
        String cs = token("cs2@example.com", StaffRoles.CUSTOMER_SERVICE);

        mvc.perform(get("/admin/v1/customers/" + id).header("Authorization", "Bearer " + cs))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.email").value("ravi@example.com"))
            .andExpect(jsonPath("$.profile.firstName").value("Ravi"))
            .andExpect(jsonPath("$.addresses").isArray())
            .andExpect(jsonPath("$.orders").isArray());
    }

    @Test
    @DisplayName("customer service can suspend and reinstate an account")
    void support_suspends_and_reinstates() throws Exception {
        UUID id = customer("meera@example.com", "9800000003", "Meera", "Iyer");
        String cs = token("cs3@example.com", StaffRoles.CUSTOMER_SERVICE);

        mvc.perform(post("/admin/v1/customers/" + id + "/disable")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT status FROM customer WHERE id = ?", String.class, id))
            .isEqualTo("DISABLED");

        mvc.perform(post("/admin/v1/customers/" + id + "/enable")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT status FROM customer WHERE id = ?", String.class, id))
            .isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("closing an account is ADMIN-only, unlike suspending one")
    void closing_is_admin_only() throws Exception {
        UUID id = customer("priya@example.com", "9800000004", "Priya", "Nair");

        mvc.perform(post("/admin/v1/customers/" + id + "/close")
                .header("Authorization", "Bearer " + token("cs4@example.com", StaffRoles.CUSTOMER_SERVICE)))
            .andExpect(status().isForbidden());

        String admin = token("admin@example.com", StaffRoles.ADMIN);
        mvc.perform(post("/admin/v1/customers/" + id + "/close")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT status FROM customer WHERE id = ?", String.class, id))
            .isEqualTo("CLOSED");
        assertThat(jdbc.queryForList(
            "SELECT staff_email FROM staff_audit WHERE action = 'CUSTOMER_CLOSED'"))
            .singleElement()
            .satisfies(row -> assertThat(row).containsEntry("staff_email", "admin@example.com"));
    }

    @Test
    @DisplayName("a closed account cannot be reactivated")
    void closed_account_cannot_be_reactivated() throws Exception {
        UUID id = customer("zara@example.com", "9800000005", "Zara", "Khan");
        String admin = token("admin2@example.com", StaffRoles.ADMIN);

        mvc.perform(post("/admin/v1/customers/" + id + "/close")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());
        mvc.perform(post("/admin/v1/customers/" + id + "/enable")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a merchandiser has no business looking up customers")
    void merchandiser_is_excluded() throws Exception {
        mvc.perform(get("/admin/v1/customers")
                .header("Authorization", "Bearer " + token("m@example.com", StaffRoles.MERCHANDISER)))
            .andExpect(status().isForbidden());
    }
}
