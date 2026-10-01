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
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * §32's collection overrides, over HTTP for the first time.
 *
 * <p>The domain service behind these has been correct and unreachable: no
 * controller mapped it, so a market that offered no payment or delivery method
 * reported a readiness BLOCKER an operator had no way to clear.
 *
 * <p>What these tests are really about is the three-state rule. An override that
 * is absent, an override that enables nothing, and an override that enables one
 * thing are three different answers to "what does this market offer", and the
 * API has to keep them apart — because two of them look identical in a list of
 * what is currently enabled.
 */
@AutoConfigureMockMvc
class WebsiteMarketConfigurationIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId;
    UUID websiteId;
    UUID websiteMarketId;
    String admin;

    @BeforeEach
    void world() {
        storeId = fixtures.store("WMC-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'WMC-WEB', 'Config Web', 'wmc.example.com', 'https://wmc.example.com',
                    'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('WMC-MKT', 'Config Market', 'ACTIVE', 'IN', 'NONE', 'wmc') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            marketId);
        websiteMarketId = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', true) RETURNING id
            """, UUID.class, websiteId, marketId);

        admin = token("wmc-admin-" + UUID.randomUUID() + "@example.com", StaffRoles.ADMIN);
    }

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private String url(String kind) {
        return "/admin/v1/websites/" + websiteId + "/markets/" + websiteMarketId
            + "/configuration/" + kind;
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, Object body)
            throws Exception {
        return request.header("Authorization", "Bearer " + admin)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    /**
     * A delivery mode the <em>website</em> offers, so the market has something to
     * narrow.
     *
     * <p>Website-level, not store-level: a market narrows its website's set, and
     * the subset rule refuses anything the parent does not offer. Seeding only
     * the store's delivery_cost rows leaves "available" empty and every write
     * correctly refused with 422 — which is the rule working, not a broken test.
     */
    private UUID websiteDeliveryMode(String code) {
        UUID modeId = jdbc.queryForObject("""
            INSERT INTO delivery_mode (code, lead_time_days, active) VALUES (?, 3, true)
             ON CONFLICT (code) DO UPDATE SET active = true RETURNING id
            """, UUID.class, code);
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            VALUES (?, ?, 'INR', 0, 99) ON CONFLICT DO NOTHING
            """, storeId, modeId);
        jdbc.update("""
            INSERT INTO website_delivery_method (website_id, delivery_mode_id, enabled, display_order)
            VALUES (?, ?, true, 1) ON CONFLICT DO NOTHING
            """, websiteId, modeId);
        return modeId;
    }

    @Test
    @DisplayName("a market with no override inherits the website, and says so")
    void no_override_means_inherit() throws Exception {
        websiteDeliveryMode("WMC-STD");

        mvc.perform(get(url("DELIVERY_METHOD")).header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inherited").value(true))
            // The parent's options are returned too — an operator cannot choose
            // what to switch off without seeing what there is to switch off.
            .andExpect(jsonPath("$.available.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("an override narrows the market to exactly what was enabled")
    void an_override_narrows() throws Exception {
        UUID standard = websiteDeliveryMode("WMC-STD");
        UUID express = websiteDeliveryMode("WMC-EXP");

        mvc.perform(as(put(url("DELIVERY_METHOD")), Map.of("assignments", List.of(
                Map.of("targetId", standard.toString(), "enabled", true, "order", 1),
                Map.of("targetId", express.toString(), "enabled", false, "order", 2)))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inherited").value(false));

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM website_market_delivery_method
             WHERE website_market_id = ? AND enabled
            """, Long.class, websiteMarketId)).isEqualTo(1);
    }

    @Test
    @DisplayName("enabling nothing is a decision, and is not the same as resetting")
    void enabling_nothing_is_not_inheriting() throws Exception {
        UUID standard = websiteDeliveryMode("WMC-STD");

        // "This market runs no delivery at all" — rows present, none enabled.
        mvc.perform(as(put(url("DELIVERY_METHOD")), Map.of("assignments", List.of(
                Map.of("targetId", standard.toString(), "enabled", false, "order", 1)))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inherited").value(false));

        // If PUT-with-nothing-enabled were treated as a reset, the rows would be
        // gone and the market would silently start offering the website's set
        // again — the opposite of what the operator asked for.
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM website_market_delivery_method WHERE website_market_id = ?",
            Long.class, websiteMarketId)).isEqualTo(1);
    }

    @Test
    @DisplayName("reset deletes the override rather than copying the website's values down")
    void reset_deletes_rather_than_copies() throws Exception {
        UUID standard = websiteDeliveryMode("WMC-STD");
        mvc.perform(as(put(url("DELIVERY_METHOD")), Map.of("assignments", List.of(
                Map.of("targetId", standard.toString(), "enabled", true, "order", 1)))))
            .andExpect(status().isOk());

        mvc.perform(delete(url("DELIVERY_METHOD")).header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inherited").value(true));

        // Copied-down values would render identically here and then stop tracking
        // the website forever after, which is a different thing from inheriting.
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM website_market_delivery_method WHERE website_market_id = ?",
            Long.class, websiteMarketId)).isZero();
    }

    @Test
    @DisplayName("every override write is audited with what the market now offers")
    void writes_are_audited() throws Exception {
        UUID standard = websiteDeliveryMode("WMC-STD");
        mvc.perform(as(put(url("DELIVERY_METHOD")), Map.of("assignments", List.of(
                Map.of("targetId", standard.toString(), "enabled", true, "order", 1)))))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM staff_audit
             WHERE action = 'WEBSITE_MARKET_CONFIGURATION_SET' AND entity_id = ?
            """, Long.class, websiteMarketId.toString()))
            .as("'who turned off card payments in the UK on Friday' has to be answerable")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("an unknown configuration kind is rejected rather than guessed")
    void unknown_kind_is_rejected() throws Exception {
        mvc.perform(get(url("PONIES")).header("Authorization", "Bearer " + admin))
            .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("a merchandiser can read a market's configuration but cannot change it")
    void read_is_wider_than_write() throws Exception {
        String merchandiser = token("wmc-merch-" + UUID.randomUUID() + "@example.com",
            StaffRoles.MERCHANDISER);

        mvc.perform(get(url("DELIVERY_METHOD")).header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isOk());

        mvc.perform(put(url("DELIVERY_METHOD"))
                .header("Authorization", "Bearer " + merchandiser)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("assignments", List.of()))))
            .andExpect(status().isForbidden());
    }
}
