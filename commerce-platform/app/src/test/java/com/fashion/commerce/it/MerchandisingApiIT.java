package com.fashion.commerce.it;

import com.fashion.commerce.user.api.*;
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
 * The back-office write surface.
 *
 * <p>Until this existed the only way to change the catalogue was hand-written
 * SQL — the one route that bypasses attribute validation, the MRP check and
 * every outbox announcement. These tests cover the two things the service suites
 * cannot: that the filter chain really separates the roles, and that a change
 * and its audit row commit together or not at all.
 */
@AutoConfigureMockMvc
class MerchandisingApiIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId, product, variant, warehouse;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-M");
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state, state_code, country,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('TEST-DC','Test DC','DISTRIBUTION_CENTER','West Bengal','19','IN',
                    true,true,true)
            ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class);
    }

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    private List<Map<String, Object>> audit(String action) {
        return jdbc.queryForList(
            "SELECT staff_email, entity_id, detail FROM staff_audit WHERE action = ?", action);
    }

    // ------------------------------------------------------------------ roles

    @Test
    @DisplayName("a merchandiser can price, an inventory operator cannot")
    void pricing_is_merchandiser_only() throws Exception {
        var body = Map.of("amount", "1299", "mrp", "1799", "currency", "INR", "minQty", 1);

        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("inv@example.com", StaffRoles.INVENTORY), body))
            .andExpect(status().isForbidden());

        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER), body))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an inventory operator can receive stock, a merchandiser cannot")
    void stock_is_inventory_only() throws Exception {
        var body = Map.of("warehouseId", warehouse.toString(), "quantity", 10, "reference", "GRN-1");

        // The separation is the point: the person counting a shelf must not be
        // able to reprice what they counted, and vice versa.
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"),
                token("merch@example.com", StaffRoles.MERCHANDISER), body))
            .andExpect(status().isForbidden());

        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"),
                token("inv@example.com", StaffRoles.INVENTORY), body))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an administrator can do both")
    void admin_spans_both() throws Exception {
        String admin = token("admin@example.com", StaffRoles.ADMIN);

        mvc.perform(as(post("/admin/v1/prices/variants/" + variant), admin,
                Map.of("amount", "1299", "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"), admin,
                Map.of("warehouseId", warehouse.toString(), "quantity", 5)))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("customer service cannot touch the catalogue")
    void support_has_no_catalogue_access() throws Exception {
        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/publish"),
                token("cs@example.com", StaffRoles.CUSTOMER_SERVICE),
                Map.of("storeCode", "IN-WEB")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an unauthenticated write is challenged")
    void anonymous_is_challenged() throws Exception {
        mvc.perform(post("/admin/v1/catalog/products/KURTA-001/publish")
                .contentType(MediaType.APPLICATION_JSON).content("{\"storeCode\":\"IN-WEB\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"));
    }

    // ------------------------------------------------------------ the writes

    @Test
    @DisplayName("publishing over HTTP makes the product visible and announces it")
    void publish_works_end_to_end() throws Exception {
        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/publish"),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("storeCode", "IN-WEB")))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("""
            SELECT visible FROM product_store WHERE product_id = ? AND store_id = ?
            """, Boolean.class, product, storeId)).isTrue();
        assertThat(jdbc.queryForList(
            "SELECT 1 FROM outbox_event WHERE event_type = 'ProductPublished'")).hasSize(1);
    }

    @Test
    @DisplayName("the MRP rule is enforced at the edge, not just in the service")
    void mrp_rule_reaches_http() throws Exception {
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("amount", "2999", "mrp", "1499", "currency", "INR", "minQty", 1)))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("price.above_mrp"));
    }

    @Test
    @DisplayName("a stock count is absolute and reaches the database")
    void count_reaches_the_database() throws Exception {
        String inv = token("inv@example.com", StaffRoles.INVENTORY);
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"), inv,
                Map.of("warehouseId", warehouse.toString(), "quantity", 20)))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/counts"), inv,
                Map.of("warehouseId", warehouse.toString(), "counted", 17, "reason", "shrinkage")))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
            "SELECT quantity_on_hand FROM stock_level WHERE variant_id = ?", Integer.class, variant))
            .isEqualTo(17);
    }

    // ------------------------------------------------------------ audit trail

    @Test
    @DisplayName("a price change names the operator who made it")
    void price_change_is_attributed() throws Exception {
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("amount", "1299", "mrp", "1799", "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());

        // price_row records the price, not the hand that set it, and "who set
        // this to 1299" is the question asked weeks later during a dispute.
        assertThat(audit("PRICE_SET")).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("staff_email", "merch@example.com");
            assertThat(row.get("detail").toString()).contains("1299");
        });
    }

    @Test
    @DisplayName("a rejected write leaves no audit row")
    void rejected_write_is_not_audited() throws Exception {
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("amount", "2999", "mrp", "1499", "currency", "INR", "minQty", 1)))
            .andExpect(status().isUnprocessableEntity());

        // An audit row for a change that rolled back asserts something happened
        // that did not, and the next person to read the trail cannot tell.
        assertThat(audit("PRICE_SET")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM price_row", Integer.class)).isZero();
    }

    @Test
    @DisplayName("stock movements are attributed too")
    void stock_is_attributed() throws Exception {
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"),
                token("inv@example.com", StaffRoles.INVENTORY),
                Map.of("warehouseId", warehouse.toString(), "quantity", 10, "reference", "GRN-77")))
            .andExpect(status().isOk());

        assertThat(audit("STOCK_RECEIVED")).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("staff_email", "inv@example.com");
            assertThat(row.get("detail").toString()).contains("GRN-77");
        });
    }

    @Test
    @DisplayName("the seeded path and the API produce the same result")
    void api_matches_what_sql_would_do() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant), merch,
                Map.of("amount", "1299", "mrp", "1799", "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());

        // The difference is not the row — it is that this route validated the
        // MRP, refused an overlap and announced the change, and raw SQL does
        // none of those.
        assertThat(jdbc.queryForObject(
            "SELECT amount FROM price_row WHERE variant_id = ?", BigDecimal.class, variant))
            .isEqualByComparingTo("1299");
        assertThat(jdbc.queryForList(
            "SELECT 1 FROM outbox_event WHERE event_type = 'PriceChanged'")).hasSize(1);
    }

    // ---------------------------------------------------------------- returns

    @Test
    @DisplayName("customer service can approve a return but not certify the inspection")
    void return_duties_are_separated() throws Exception {
        String cs = token("cs@example.com", StaffRoles.CUSTOMER_SERVICE);

        // Approving and booking a collection is support's job.
        mvc.perform(post("/admin/v1/returns/RET-X/approve")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isNotFound());   // reached the controller, no such return

        // Certifying that a garment came back resellable, and releasing the
        // money, is not — the person who wants the customer happy must not also
        // be the one signing off the inspection.
        mvc.perform(as(post("/admin/v1/returns/RET-X/inspect"), cs,
                Map.of("results", List.of(Map.of(
                    "returnEntryId", UUID.randomUUID().toString(), "passed", true)))))
            .andExpect(status().isForbidden());
        mvc.perform(post("/admin/v1/returns/RET-X/refund")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("the warehouse can inspect and refund")
    void inventory_can_settle_returns() throws Exception {
        String inv = token("inv@example.com", StaffRoles.INVENTORY);

        mvc.perform(post("/admin/v1/returns/RET-X/refund")
                .header("Authorization", "Bearer " + inv))
            .andExpect(status().isNotFound());   // authorised; the return simply does not exist
    }

    @Test
    @DisplayName("a merchandiser has no business in returns at all")
    void merchandiser_is_excluded_from_returns() throws Exception {
        mvc.perform(post("/admin/v1/returns/RET-X/approve")
                .header("Authorization", "Bearer " + token("m@example.com", StaffRoles.MERCHANDISER)))
            .andExpect(status().isForbidden());
    }
}
