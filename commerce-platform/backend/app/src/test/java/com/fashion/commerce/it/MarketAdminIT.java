package com.fashion.commerce.it;

import com.fashion.commerce.user.api.AuthTokens;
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

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The admin surface for Markets and WebsiteMarkets: §33's endpoints, §36's
 * roles, §37's audit trail and §35's readiness.
 */
@AutoConfigureMockMvc
class MarketAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.user.api.RoleService roles;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId;
    UUID websiteId;
    String admin;

    @BeforeEach
    void world() {
        storeId = fixtures.store("MKT-ADM-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'MKT-ADM-WEB', 'Admin Web', 'mktadm.example.com',
                    'https://mktadm.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        admin = token("market-admin-" + UUID.randomUUID() + "@example.com", StaffRoles.ADMIN);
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

    private String createMarket(String code) throws Exception {
        String response = mvc.perform(as(post("/admin/v1/markets"), admin, Map.of(
                "code", code, "name", code + " Market", "defaultCountry", "IN",
                "defaultCurrency", "INR", "expectedVersion", 0)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asText();
    }

    @Test
    @DisplayName("an admin creates a market, gives it countries, and activates it")
    void market_lifecycle() throws Exception {
        String marketId = createMarket("ADM-IN");

        mvc.perform(as(post("/admin/v1/markets/" + marketId + "/countries"), admin,
                Map.of("countryCode", "IN", "isDefault", true)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.countries[0].countryCode").value("IN"));

        mvc.perform(as(patch("/admin/v1/markets/" + marketId + "/status"), admin,
                Map.of("status", "ACTIVE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("adding a country as the default actually makes it the default")
    void the_default_flag_survives_the_round_trip() throws Exception {
        String marketId = createMarket("ADM-RT");

        // The first country added to a market takes the merge path, because
        // MarketCountry's id is assigned rather than generated. Mutating the
        // detached argument instead of the managed copy lost the flag silently:
        // the request succeeded, the row appeared, and the market ended up with
        // no default country at all.
        mvc.perform(as(post("/admin/v1/markets/" + marketId + "/countries"), admin,
                Map.of("countryCode", "IN", "isDefault", true)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.countries[0].isDefault").value(true));

        assertThat(jdbc.queryForObject(
            "SELECT is_default FROM market_country WHERE market_id = ?::uuid AND country_code = 'IN'",
            Boolean.class, marketId)).isTrue();
    }

    @Test
    @DisplayName("every market write leaves an audit trail")
    void writes_are_audited() throws Exception {
        String marketId = createMarket("ADM-AUD");

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM staff_audit
             WHERE action = 'MARKET_CREATED' AND entity_id = ?
            """, Long.class, marketId))
            .as("'who turned the UK off on Friday' has to be answerable")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("a merchandiser can read markets but cannot change one")
    void read_is_wider_than_write() throws Exception {
        String merchandiser = token("mkt-merch-" + UUID.randomUUID() + "@example.com",
            StaffRoles.MERCHANDISER);

        mvc.perform(get("/admin/v1/markets").header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isOk());

        mvc.perform(as(post("/admin/v1/markets"), merchandiser, Map.of(
                "code", "ADM-NOPE", "name", "Nope", "expectedVersion", 0)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a role reaches a market route without any rule naming that role")
    void permissions_authorise_not_role_names() throws Exception {
        String merchandiser = token("mkt-perm-" + UUID.randomUUID() + "@example.com",
            StaffRoles.MERCHANDISER);

        // No rule mentions MERCHANDISER any more — the market routes name
        // MARKET_VIEW, and the role reaches them solely because role_permission
        // grants it. Under the old rules that table was written by migrations and
        // read by nothing.
        mvc.perform(get("/admin/v1/markets").header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("revoking a permission takes effect on the next request, not at token expiry")
    void a_revoke_applies_immediately() throws Exception {
        String merchandiser = token("mkt-revoke-" + UUID.randomUUID() + "@example.com",
            StaffRoles.MERCHANDISER);
        mvc.perform(get("/admin/v1/markets").header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isOk());

        roles.revokePermission(StaffRoles.MERCHANDISER, "MARKET_VIEW");
        try {
            // The same token, now unauthorised. Carrying permissions as a JWT
            // claim would have kept it working until the token expired — which is
            // not what an operator means when they click revoke.
            mvc.perform(get("/admin/v1/markets").header("Authorization", "Bearer " + merchandiser))
                .andExpect(status().isForbidden());
        } finally {
            roles.grantPermission(StaffRoles.MERCHANDISER, "MARKET_VIEW");
        }
    }

    @Test
    @DisplayName("effective configuration reports which level decided each value")
    void effective_configuration_reports_its_sources() throws Exception {
        String marketId = createMarket("ADM-EFF");
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?::uuid,'IN',true)",
            marketId);

        String wmId = assignMarket(marketId);
        // Configured, because this test is about reporting sources — the empty
        // case is covered by readiness, which must describe it rather than fail.
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?::uuid, 'INR', true, true)
            """, wmId);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?::uuid, 'en-IN', true, true)
            """, wmId);

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/markets/" + wmId
                    + "/effective-configuration")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currency.value").value("INR"))
            .andExpect(jsonPath("$.currency.source").value("WEBSITE_MARKET"))
            .andExpect(jsonPath("$.supportedCountries[0]").value("IN"));
    }

    @Test
    @DisplayName("readiness names what is missing instead of only refusing")
    void readiness_lists_blockers() throws Exception {
        String marketId = createMarket("ADM-RDY");
        String wmId = assignMarket(marketId);

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/markets/" + wmId + "/readiness")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ready").value(false))
            // No countries and no delivery — and the report says so rather than
            // making an operator guess. Payment is intentionally not a blocker:
            // the store's enabled COD policy is a valid payment capability.
            .andExpect(jsonPath("$.issues[?(@.check == 'market.countries')]").exists())
            .andExpect(jsonPath("$.issues[?(@.check == 'market.delivery')]").exists())
            // And the currency gap is named too, rather than surfacing as a 422
            // from the resolver with no indication of which setting was missing.
            .andExpect(jsonPath("$.issues[?(@.check == 'market.currency')]").exists());
    }

    @Test
    @DisplayName("readiness names a market whose own currency it cannot actually offer")
    void readiness_reports_a_currency_the_market_cannot_offer() throws Exception {
        // A Gulf market declaring AED, assigned to a website that trades in INR.
        // The subset rule says INR wins — a child narrows its parent, never widens
        // it — so the shopper is quoted rupees, correctly and silently. This is
        // the check that stops it being silent.
        // A known currency, but not one this store or website has enabled — which
        // is exactly the situation being tested.
        jdbc.update("INSERT INTO currency (code) VALUES ('AED') ON CONFLICT DO NOTHING");

        String marketId = mvc.perform(as(post("/admin/v1/markets"), admin, Map.of(
                "code", "ADM-GULF", "name", "Gulf", "defaultCountry", "AE",
                "defaultCurrency", "AED", "expectedVersion", 0)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        marketId = json.readTree(marketId).get("id").asText();
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?::uuid,'AE',true)",
            marketId);

        String wmId = assignMarket(marketId);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?::uuid, 'INR', true, true)
            """, wmId);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?::uuid, 'en-IN', true, true)
            """, wmId);

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/markets/" + wmId + "/readiness")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.issues[?(@.check == 'market.currency_mismatch')]").exists())
            // A warning: trading a Gulf market in INR is a legitimate decision,
            // and only the operator knows whether this one was deliberate.
            .andExpect(jsonPath("$.issues[?(@.check == 'market.currency_mismatch')].severity")
                .value(org.hamcrest.Matchers.hasItem("WARNING")));
    }

    @Test
    @DisplayName("activation refuses exactly what readiness reports as a blocker")
    void activation_and_readiness_cannot_disagree() throws Exception {
        String marketId = createMarket("ADM-GATE");
        String wmId = assignMarket(marketId);

        String report = mvc.perform(get("/admin/v1/websites/" + websiteId + "/markets/" + wmId
                    + "/readiness").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(report).get("ready").asBoolean())
            .as("this market has no countries, payment or delivery")
            .isFalse();

        // The two used to run separate rule sets, so a screen could report a
        // market ready and the activation refuse it — with nothing to say which
        // was right. One evaluator now answers both.
        mvc.perform(as(patch("/admin/v1/websites/" + websiteId + "/markets/" + wmId + "/status"),
                admin, Map.of("status", "ACTIVE")))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("website_market.not_ready"));
    }

    @Test
    @DisplayName("a warning does not block activation")
    void warnings_do_not_block() throws Exception {
        String marketId = createMarket("ADM-WARN");
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?::uuid,'IN',true)",
            marketId);
        jdbc.update("UPDATE market SET status = 'ACTIVE', tax_regime = 'NONE' WHERE id = ?::uuid",
            marketId);
        String wmId = assignMarket(marketId);
        payAndShip(wmId);

        // No products are assigned to this store, which readiness reports as a
        // warning. Treating warnings as refusals would make every optional field
        // mandatory and the report useless.
        mvc.perform(as(patch("/admin/v1/websites/" + websiteId + "/markets/" + wmId + "/status"),
                admin, Map.of("status", "ACTIVE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    /** The blockers every market needs before it can trade at all. */
    private void payAndShip(String wmId) {
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?::uuid, 'INR', true, true)
            """, wmId);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?::uuid, 'en-IN', true, true)
            """, wmId);
        UUID warehouse = fixtures.warehouse("ADM-WH");
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?) "
            + "ON CONFLICT DO NOTHING", storeId, warehouse);

        UUID legalEntity = jdbc.queryForObject("""
            INSERT INTO legal_entity (code, legal_name) VALUES ('ADM-LE', 'Adm Ltd')
             ON CONFLICT (code) DO UPDATE SET legal_name = EXCLUDED.legal_name RETURNING id
            """, UUID.class);
        UUID account = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id, active)
            VALUES (?, 'stub', 'acct_adm', true) RETURNING id
            """, UUID.class, legalEntity);
        jdbc.update("""
            INSERT INTO website_payment_method (website_id, merchant_account_id, enabled, display_order)
            VALUES (?, ?, true, 1) ON CONFLICT DO NOTHING
            """, websiteId, account);
        jdbc.update("""
            INSERT INTO store_merchant_account(store_id, merchant_account_id, priority, active)
            VALUES (?, ?, 0, true) ON CONFLICT (store_id, merchant_account_id) DO NOTHING
            """, storeId, account);

        UUID mode = jdbc.queryForObject("""
            INSERT INTO delivery_mode (code, lead_time_days, active) VALUES ('adm-std', 3, true)
             ON CONFLICT (code) DO UPDATE SET active = true RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO website_delivery_method (website_id, delivery_mode_id, enabled, display_order)
            VALUES (?, ?, true, 1) ON CONFLICT DO NOTHING
            """, websiteId, mode);

        UUID product = fixtures.product("ADM-PROD");
        UUID variant = fixtures.variant(product, "ADM-PROD-M");
        // Assigned to the store as well as priced: the pricing check asks what a
        // shopper *here* could be shown, so a price on a product this store does
        // not carry is not an answer.
        jdbc.update("INSERT INTO product_store (product_id, store_id) VALUES (?,?) "
            + "ON CONFLICT DO NOTHING", product, storeId);
        jdbc.update("INSERT INTO price_row (variant_id, currency, amount) VALUES (?,?,?) "
            + "ON CONFLICT DO NOTHING", variant, "INR", new java.math.BigDecimal("999"));
    }

    @Test
    @DisplayName("readiness reads a draft market, or activation could never happen")
    void readiness_works_on_a_draft() throws Exception {
        String marketId = createMarket("ADM-DRAFT");
        String wmId = assignMarket(marketId);

        assertThat(jdbc.queryForObject(
            "SELECT status FROM website_market WHERE id = ?::uuid", String.class, wmId))
            .isEqualTo("DRAFT");

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/markets/" + wmId + "/readiness")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());
    }

    private String assignMarket(String marketId) throws Exception {
        String response = mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/markets"),
                admin, Map.of("marketId", marketId)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asText();
    }
}
