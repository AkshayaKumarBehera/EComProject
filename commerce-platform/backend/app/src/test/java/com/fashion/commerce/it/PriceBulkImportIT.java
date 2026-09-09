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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The repricing worksheet round trip: export current prices, edit them
 * somewhere else, import the result. Each row is applied independently — see
 * {@code PriceAdminController.bulkImport} for why a bad row cannot discard
 * the rest of a large file.
 */
@AutoConfigureMockMvc
class PriceBulkImportIT extends AbstractIntegrationTest {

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

    @Test
    @DisplayName("export lists active SKUs with their current base price")
    void exports_active_skus_with_current_prices() throws Exception {
        UUID product = fixtures.product("BULK-001");
        UUID variant = fixtures.variant(product, "BULK-001-S");
        jdbc.update("UPDATE product_variant SET status='ACTIVE' WHERE id=?", variant);

        String merch = token("merch-bulk1@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant), merch,
                Map.of("amount", 999, "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/prices/export").param("currency", "INR")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.sku=='BULK-001-S')].amount").value(999.0));
    }

    @Test
    @DisplayName("bulk import applies every valid row and reports why the invalid ones failed")
    void bulk_import_applies_valid_rows_and_reports_errors() throws Exception {
        UUID product = fixtures.product("BULK-002");
        UUID variant = fixtures.variant(product, "BULK-002-M");
        jdbc.update("UPDATE product_variant SET status='ACTIVE' WHERE id=?", variant);

        String merch = token("merch-bulk2@example.com", StaffRoles.MERCHANDISER);
        List<Map<String, Object>> rows = List.of(
            Map.of("sku", "BULK-002-M", "amount", 1499),
            Map.of("sku", "NO-SUCH-SKU", "amount", 500),
            Map.of("sku", "BULK-002-M", "amount", -10));

        mvc.perform(as(post("/admin/v1/prices/bulk-import").param("currency", "INR"), merch, rows))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].sku").value("BULK-002-M"))
            .andExpect(jsonPath("$[0].success").value(true))
            .andExpect(jsonPath("$[1].sku").value("NO-SUCH-SKU"))
            .andExpect(jsonPath("$[1].success").value(false))
            .andExpect(jsonPath("$[2].success").value(false))
            .andExpect(jsonPath("$[2].error").value("Amount must be a positive number"));

        mvc.perform(get("/admin/v1/prices/export").param("currency", "INR")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.sku=='BULK-002-M')].amount").value(1499.0));
    }

    @Test
    @DisplayName("customer service cannot bulk-import prices")
    void customer_service_is_excluded() throws Exception {
        String support = token("support-bulk1@example.com", StaffRoles.CUSTOMER_SERVICE);
        mvc.perform(as(post("/admin/v1/prices/bulk-import"), support, List.of()))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an oversized batch is refused outright")
    void oversized_batch_is_refused() throws Exception {
        List<Map<String, Object>> rows = java.util.stream.IntStream.range(0, 5001)
            .mapToObj(i -> Map.<String, Object>of("sku", "SKU-" + i, "amount", 100))
            .toList();

        String merch = token("merch-bulk3@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/prices/bulk-import"), merch, rows))
            .andExpect(status().isBadRequest());
    }
}
