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
 * Warehouse administration — a fulfilment location, never a sales channel.
 * INVENTORY-or-ADMIN, matching Stock's existing role split: the person
 * running fulfilment configures where stock lives.
 */
@AutoConfigureMockMvc
class WarehouseAdminIT extends AbstractIntegrationTest {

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

    private Map<String, Object> newWarehouseBody(String code) {
        return Map.ofEntries(
            Map.entry("code", code), Map.entry("warehouseType", "DISTRIBUTION_CENTER"),
            Map.entry("name", code + " DC"), Map.entry("displayName", code),
            Map.entry("line1", "1 Test Road"), Map.entry("city", "Bengaluru"),
            Map.entry("state", "Karnataka"), Map.entry("stateCode", "29"),
            Map.entry("postalCode", "560001"), Map.entry("country", "IN"),
            Map.entry("phone", "9999999999"), Map.entry("pickupEnabled", false),
            Map.entry("shipsOrders", true), Map.entry("sourcingEnabled", true),
            Map.entry("sourcingPriority", 10));
    }

    @Test
    @DisplayName("an inventory operator creates a warehouse, edits it, and can take it offline")
    void inventory_manages_a_warehouse_lifecycle() throws Exception {
        String inv = token("inv@example.com", StaffRoles.INVENTORY);

        mvc.perform(as(post("/admin/v1/warehouses"), inv, newWarehouseBody("WH-SMOKE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("WH-SMOKE"))
            .andExpect(jsonPath("$.active").value(true));

        mvc.perform(as(put("/admin/v1/warehouses/WH-SMOKE"), inv, Map.ofEntries(
                Map.entry("name", "Renamed DC"), Map.entry("displayName", "Renamed"),
                Map.entry("line1", "2 Test Road"), Map.entry("city", "Bengaluru"),
                Map.entry("state", "Karnataka"), Map.entry("stateCode", "29"),
                Map.entry("postalCode", "560002"), Map.entry("country", "IN"),
                Map.entry("phone", "8888888888"), Map.entry("pickupEnabled", true),
                Map.entry("shipsOrders", true), Map.entry("sourcingEnabled", true),
                Map.entry("sourcingPriority", 20))))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/warehouses/WH-SMOKE").header("Authorization", "Bearer " + inv))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Renamed DC"))
            .andExpect(jsonPath("$.pickupEnabled").value(true));

        mvc.perform(post("/admin/v1/warehouses/WH-SMOKE/deactivate")
                .header("Authorization", "Bearer " + inv))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
            "SELECT active FROM warehouse WHERE code = ?", Boolean.class, "WH-SMOKE")).isFalse();

        mvc.perform(post("/admin/v1/warehouses/WH-SMOKE/activate")
                .header("Authorization", "Bearer " + inv))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
            "SELECT active FROM warehouse WHERE code = ?", Boolean.class, "WH-SMOKE")).isTrue();
    }

    @Test
    @DisplayName("a duplicate warehouse code is refused")
    void duplicate_warehouse_code_is_refused() throws Exception {
        String inv = token("inv@example.com", StaffRoles.INVENTORY);
        mvc.perform(as(post("/admin/v1/warehouses"), inv, newWarehouseBody("WH-DUP")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/warehouses"), inv, newWarehouseBody("WH-DUP")))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a merchandiser cannot manage warehouses")
    void merchandiser_cannot_manage_warehouses() throws Exception {
        mvc.perform(as(post("/admin/v1/warehouses"), token("merch@example.com", StaffRoles.MERCHANDISER),
                newWarehouseBody("WH-X")))
            .andExpect(status().isForbidden());
    }
}
