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

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Store administration, and who may touch it.
 *
 * <p>ADMIN-only, unlike catalogue writes: a store's currency, locale and
 * checkout policy are load-bearing for every price row and cart that
 * already assumes them, a bigger blast radius than a merchandiser's usual
 * writes to a product or a category.
 */
@AutoConfigureMockMvc
class StoreAdminIT extends AbstractIntegrationTest {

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

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    @Test
    @DisplayName("an admin creates a store, edits it, and can take it offline")
    void admin_manages_a_store_lifecycle() throws Exception {
        String admin = token("admin@example.com", StaffRoles.ADMIN);

        mvc.perform(as(post("/admin/v1/stores"), admin, Map.of(
                "code", "IN-SMOKE", "name", "Smoke Store", "defaultLocale", "en-IN",
                "defaultCurrency", "INR", "country", "IN", "timezone", "Asia/Kolkata",
                "returnWindowDays", 14)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("IN-SMOKE"))
            .andExpect(jsonPath("$.active").value(true));

        mvc.perform(as(put("/admin/v1/stores/IN-SMOKE"), admin, Map.of(
                "name", "Smoke Store Renamed", "country", "IN", "timezone", "Asia/Kolkata",
                "returnWindowDays", 30)))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/stores/IN-SMOKE").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Smoke Store Renamed"))
            .andExpect(jsonPath("$.returnWindowDays").value(30));

        mvc.perform(post("/admin/v1/stores/IN-SMOKE/deactivate")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
            "SELECT active FROM store WHERE code = ?", Boolean.class, "IN-SMOKE")).isFalse();

        mvc.perform(post("/admin/v1/stores/IN-SMOKE/activate")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
            "SELECT active FROM store WHERE code = ?", Boolean.class, "IN-SMOKE")).isTrue();
    }

    @Test
    @DisplayName("a duplicate store code is refused")
    void duplicate_store_code_is_refused() throws Exception {
        String admin = token("admin@example.com", StaffRoles.ADMIN);
        var body = Map.of("code", "IN-DUP", "name", "First", "defaultLocale", "en-IN",
            "defaultCurrency", "INR", "country", "IN", "timezone", "Asia/Kolkata", "returnWindowDays", 7);

        mvc.perform(as(post("/admin/v1/stores"), admin, body)).andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/stores"), admin, body)).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("every write records who did it")
    void store_writes_are_attributed() throws Exception {
        String admin = token("admin@example.com", StaffRoles.ADMIN);
        mvc.perform(as(post("/admin/v1/stores"), admin, Map.of(
                "code", "IN-AUDIT", "name", "Audited Store", "defaultLocale", "en-IN",
                "defaultCurrency", "INR", "country", "IN", "timezone", "Asia/Kolkata",
                "returnWindowDays", 7)))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForList(
            "SELECT staff_email FROM staff_audit WHERE action = 'STORE_CREATED' AND entity_id = 'IN-AUDIT'"))
            .singleElement()
            .satisfies(row -> assertThat(row).containsEntry("staff_email", "admin@example.com"));
    }

    @Test
    @DisplayName("a merchandiser cannot manage stores")
    void merchandiser_cannot_manage_stores() throws Exception {
        mvc.perform(as(post("/admin/v1/stores"), token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("code", "IN-X", "name", "X", "defaultLocale", "en-IN", "defaultCurrency", "INR",
                       "country", "IN", "timezone", "Asia/Kolkata", "returnWindowDays", 7)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an unauthenticated request is challenged")
    void anonymous_is_challenged() throws Exception {
        mvc.perform(get("/admin/v1/stores"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"));
    }
}
