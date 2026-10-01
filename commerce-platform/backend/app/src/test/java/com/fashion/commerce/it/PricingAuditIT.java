package com.fashion.commerce.it;

import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who changed a price, and what it was before.
 *
 * <p>The contextual pricing surface built from V56 onward wrote nothing to the
 * trail: price lists, entries, FX rates, rounding rules and — once V60 moved
 * customer pricing onto them — the rules and overrides that decide what every
 * B2B customer pays. A price is the single most disputed thing this platform
 * records, and "who set this and what was it before" was unanswerable for all
 * of it.
 *
 * <p>Asserted at the HTTP boundary rather than against the façade, because the
 * defect was never that the façade did not audit — it was that the controllers
 * did not go through one.
 */
@AutoConfigureMockMvc
class PricingAuditIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId;
    UUID organization;
    UUID sku;
    String email;
    String token;

    @BeforeEach
    void world() {
        storeId = fixtures.store("PRICE-AUDIT");
        UUID product = fixtures.product("SHIRT-AUDIT");
        sku = fixtures.variant(product, "SHIRT-AUDIT-M");
        organization = jdbc.queryForObject(
            "INSERT INTO organization (code, name) VALUES ('ACME-AUDIT', 'Acme') RETURNING id",
            UUID.class);
        jdbc.update("INSERT INTO currency (code, display_digits) VALUES ('USD', 2) "
            + "ON CONFLICT DO NOTHING");
        email = "pricer-" + UUID.randomUUID() + "@example.com";
        tx.executeWithoutResult(s ->
            staff.create(email, PASSWORD, "Test", "Pricer", Set.of(StaffRoles.ADMIN)));
        token = tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, Object body)
            throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    /** Map.of caps at ten pairs and a rule request has more than that. */
    private static Map<String, Object> body(Object... pairs) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) map.put(String.valueOf(pairs[i]), pairs[i + 1]);
        return map;
    }

    private List<Map<String, Object>> trailFor(String entityType) {
        return jdbc.queryForList("""
            SELECT action, staff_email, detail::text AS detail FROM staff_audit
             WHERE entity_type = ? ORDER BY created_at
            """, entityType);
    }

    @Test
    @DisplayName("a pricing rule records who created it and who took it live")
    void rule_writes_are_attributed() throws Exception {
        String created = mvc.perform(as(post("/admin/v1/price-rules"), body(
                "code", "ACME-ALL", "name", "Acme everything",
                "scopeType", "ORGANIZATION", "scopeId", organization.toString(),
                "targetType", "ALL_PRODUCTS",
                "adjustmentType", "PERCENT_DISCOUNT", "adjustmentValue", 20,
                "priority", 0, "stackingPolicy", "EXCLUSIVE",
                "promotionPolicy", "ALLOW_PROMOTIONS", "tiers", List.of())))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        UUID ruleId = UUID.fromString(json.readTree(created).get("priceRuleId").asText());

        long version = jdbc.queryForObject(
            "SELECT row_version FROM price_rule WHERE id = ?", Long.class, ruleId);
        mvc.perform(as(patch("/admin/v1/price-rules/{id}/status", ruleId),
                Map.of("version", version, "status", "ACTIVE"))).andExpect(status().isOk());

        List<Map<String, Object>> trail = trailFor("PRICE_RULE");
        assertThat(trail).extracting(row -> row.get("action"))
            .containsExactly("PRICE_RULE_CREATED", "PRICE_RULE_STATUS_CHANGED");
        assertThat(trail).allSatisfy(row -> assertThat(row.get("staff_email")).isEqualTo(email));

        assertThat(trail.get(0).get("detail").toString())
            .contains("ACME-ALL").contains("ORGANIZATION").contains("PERCENT_DISCOUNT");
        assertThat(trail.get(1).get("detail").toString())
            .as("activation is the moment a rule starts moving money, so it carries the scope")
            .contains("\"previousStatus\": \"DRAFT\"").contains("\"status\": \"ACTIVE\"")
            .contains(organization.toString());
    }

    @Test
    @DisplayName("a negotiated price records the party, the SKU and the amount")
    void override_writes_are_attributed() throws Exception {
        mvc.perform(as(post("/admin/v1/price-overrides"), Map.of(
                "scopeType", "ORGANIZATION", "partyId", organization.toString(),
                "skuId", sku.toString(), "currencyCode", "USD",
                "fixedPrice", 39, "listPrice", 69,
                "reason", "Negotiated 2026-03", "priority", 0)))
            .andExpect(status().isOk());

        List<Map<String, Object>> trail = trailFor("PRICE_OVERRIDE");
        assertThat(trail).singleElement().satisfies(row -> {
            assertThat(row.get("action")).isEqualTo("PRICE_OVERRIDE_CREATED");
            assertThat(row.get("staff_email")).isEqualTo(email);
            assertThat(row.get("detail").toString())
                .contains(organization.toString()).contains(sku.toString())
                .contains("39").contains("Negotiated 2026-03");
        });
    }

    @Test
    @DisplayName("a price list status change records what the status was before")
    void price_list_status_change_carries_the_previous_value() throws Exception {
        String created = mvc.perform(as(post("/admin/v1/price-lists"), Map.of(
                "code", "USA-RETAIL", "name", "USA retail", "currency", "USD",
                "storeId", storeId.toString(), "priceType", "MARKET",
                "promotionPolicy", "ALLOW_PROMOTIONS", "priority", 10,
                "fxFallbackEnabled", false)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        UUID listId = UUID.fromString(json.readTree(created).get("priceListId").asText());

        long version = jdbc.queryForObject(
            "SELECT row_version FROM price_list WHERE id = ?", Long.class, listId);
        mvc.perform(as(patch("/admin/v1/price-lists/{id}/status", listId),
                Map.of("version", version, "status", "ACTIVE"))).andExpect(status().isOk());

        List<Map<String, Object>> trail = trailFor("PRICE_LIST");
        assertThat(trail).extracting(row -> row.get("action"))
            .containsExactly("PRICE_LIST_CREATED", "PRICE_LIST_STATUS_CHANGED");
        assertThat(trail.get(1).get("detail").toString())
            .as("the question asked later is what it was before, not merely that it changed")
            .contains("\"previousStatus\": \"DRAFT\"").contains("\"status\": \"ACTIVE\"");
    }

    @Test
    @DisplayName("an FX rate publication is attributed")
    void fx_rate_writes_are_attributed() throws Exception {
        jdbc.update("INSERT INTO currency (code, display_digits) VALUES ('INR', 2) "
            + "ON CONFLICT DO NOTHING");
        mvc.perform(as(post("/admin/v1/fx-rates"), Map.of(
                "baseCurrency", "INR", "targetCurrency", "USD", "rate", 0.01179,
                "provider", "TEST", "validFrom", "2026-01-01T00:00:00Z")))
            .andExpect(status().isOk());

        assertThat(trailFor("FX_RATE")).singleElement().satisfies(row -> {
            assertThat(row.get("action")).isEqualTo("FX_RATE_CREATED");
            assertThat(row.get("staff_email")).isEqualTo(email);
            assertThat(row.get("detail").toString()).contains("INR").contains("USD");
        });
    }

    @Test
    @DisplayName("a refused write leaves no audit row behind")
    void a_rejected_write_is_not_audited() throws Exception {
        // The audit row commits or rolls back with the change it describes.
        // A discount over 100% is refused by the command's own validation, and
        // a trail that recorded it would describe an edit that never happened.
        mvc.perform(as(post("/admin/v1/price-rules"), body(
                "code", "IMPOSSIBLE", "name", "Impossible",
                "scopeType", "ORGANIZATION", "scopeId", organization.toString(),
                "targetType", "ALL_PRODUCTS",
                "adjustmentType", "PERCENT_DISCOUNT", "adjustmentValue", 150,
                "priority", 0, "stackingPolicy", "EXCLUSIVE",
                "promotionPolicy", "ALLOW_PROMOTIONS", "tiers", List.of())))
            .andExpect(MockMvcResultMatchers.status().isUnprocessableEntity());

        assertThat(trailFor("PRICE_RULE")).isEmpty();
    }
}
