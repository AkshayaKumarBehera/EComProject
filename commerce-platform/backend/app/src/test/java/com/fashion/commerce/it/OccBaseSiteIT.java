package com.fashion.commerce.it;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Site and store configuration.
 *
 * <p>This is what an OCC client reads before it does anything else — which
 * currencies exist, which languages, where a parcel can be collected. Getting it
 * wrong does not throw; the storefront simply configures itself incorrectly and
 * every page after that is subtly off.
 */
@AutoConfigureMockMvc
class OccBaseSiteIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired com.fashion.commerce.user.persistence.OAuthClientRepository clients;
    @Autowired com.fashion.commerce.user.api.OAuthTokenService tokens;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, shop;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        // market_code is a foreign key, so the market has to exist first.
        jdbc.update("INSERT INTO market (code, name, country, default_currency, "
                  + "default_locale, tax_regime, url_prefix, active) "
                  + "VALUES ('IN','India','IN','INR','en-IN','IN_GST','in',true) "
                  + "ON CONFLICT (code) DO NOTHING");
        jdbc.update("UPDATE store SET market_code = 'IN', country = 'IN', "
                  + "timezone = 'Asia/Kolkata' WHERE id = ?", storeId);
        jdbc.update("INSERT INTO store_locale (store_id, locale, position) "
                  + "VALUES (?, 'en-IN', 10) ON CONFLICT DO NOTHING", storeId);
        jdbc.update("INSERT INTO store_currency (store_id, currency) VALUES (?, 'INR') "
                  + "ON CONFLICT DO NOTHING", storeId);

        // A second language, so "the list" is not trivially the default repeated
        // back.
        jdbc.update("INSERT INTO locale (code, name, active) VALUES ('hi-IN','Hindi',true) "
                  + "ON CONFLICT (code) DO NOTHING");
        jdbc.update("INSERT INTO store_locale (store_id, locale, position) VALUES (?, 'hi-IN', 20) "
                  + "ON CONFLICT DO NOTHING", storeId);

        jdbc.update("INSERT INTO delivery_mode (code, active, lead_time_days) "
                  + "VALUES ('standard', true, 5) ON CONFLICT (code) DO NOTHING");
        jdbc.update("""
            INSERT INTO delivery_mode_translation (delivery_mode_id, locale, name, description)
            SELECT id, 'en-IN', 'Standard Delivery', 'Arrives in about a week'
              FROM delivery_mode WHERE code = 'standard' ON CONFLICT DO NOTHING
            """);
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            SELECT ?, id, 'INR', 0, 99 FROM delivery_mode WHERE code = 'standard'
            ON CONFLICT DO NOTHING
            """, storeId);
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            SELECT ?, id, 'INR', 999, 0 FROM delivery_mode WHERE code = 'standard'
            ON CONFLICT DO NOTHING
            """, storeId);

        shop = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, display_name, warehouse_type, pickup_enabled,
                                   latitude, longitude, line1, city, state, state_code,
                                   postal_code, country, phone, ships_orders,
                                   sourcing_enabled, active)
            VALUES ('KOL-PARK','Park Street','Kala Park Street','RETAIL_STORE', true,
                    22.5535, 88.3520, '18 Park Street','Kolkata','West Bengal','19',
                    '700016','IN','+913322001100', true, true, true)
            RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)",
            storeId, shop);
        // A distribution centre, which must not appear as somewhere to collect.
        UUID dc = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, pickup_enabled, state_code,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','Kolkata DC','DISTRIBUTION_CENTER', false, '19', true, true, true)
            RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)",
            storeId, dc);
    }

    private MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request) {
        String id = "basesite-test-client";
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode("s3cret-value"), "Test",
            java.util.Set.of("client_credentials"), java.util.Set.of("basic"))));
        return request.header("Authorization", "Bearer "
            + tokens.issue("client_credentials", id, "s3cret-value", null, null, null)
                .access_token());
    }

    // ------------------------------------------------------------- 3.2.1 sites

    @Test
    @DisplayName("base sites list every active site with its store")
    void base_sites() throws Exception {
        mvc.perform(authed(get("/occ/v2/basesites")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.baseSites[0].uid").value("IN-WEB"))
            .andExpect(jsonPath("$.baseSites[0].channel").value("B2C"))
            .andExpect(jsonPath("$.baseSites[0].locale").value("en-IN"))
            .andExpect(jsonPath("$.baseSites[0].defaultLanguage.isocode").value("en-IN"))
            // The contract says the store comes back in FULL detail.
            .andExpect(jsonPath("$.baseSites[0].stores[0].name").value("IN-WEB"))
            .andExpect(jsonPath("$.baseSites[0].stores[0].languages.length()").value(2));
    }

    @Test
    @DisplayName("fields=BASIC omits the store")
    void base_sites_basic() throws Exception {
        mvc.perform(authed(get("/occ/v2/basesites")).param("fields", "BASIC"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.baseSites[0].uid").value("IN-WEB"))
            .andExpect(jsonPath("$.baseSites[0].stores.length()").value(0));
    }

    @Test
    @DisplayName("whether prices are net or gross is published")
    void base_site_publishes_pricing_mode() throws Exception {
        // It changes what every figure on the site means, so a client
        // configuring itself has to be told.
        mvc.perform(authed(get("/occ/v2/basesites")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.baseSites[0].settings.netPricing").exists())
            .andExpect(jsonPath("$.baseSites[0].settings.market").exists());
    }

    @Test
    @DisplayName("the site list needs a token")
    void base_sites_are_secured() throws Exception {
        mvc.perform(get("/occ/v2/basesites"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().string(""));
    }

    // ------------------------------------------------------------ 3.3.1 store

    @Test
    @DisplayName("a base store carries the commercial configuration")
    void base_store() throws Exception {
        mvc.perform(authed(get("/occ/v2/IN-WEB/basestores/IN-WEB")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("IN-WEB"))
            // GST is computed here, not by an external engine — false is the
            // honest answer rather than silence.
            .andExpect(jsonPath("$.externalTaxEnabled").value(false))
            .andExpect(jsonPath("$.defaultCurrency.isocode").value("INR"))
            .andExpect(jsonPath("$.defaultCurrency.symbol").exists())
            .andExpect(jsonPath("$.defaultLanguage.isocode").value("en-IN"))
            .andExpect(jsonPath("$.languages.length()").value(2))
            .andExpect(jsonPath("$.deliveryCountries[0].isocode").value("IN"));
    }

    @Test
    @DisplayName("delivery modes are quoted at their entry price")
    void base_store_delivery_modes() throws Exception {
        // The ladder makes this free above ₹999; "delivery from ₹99" is what a
        // site-configuration answer means, so the bottom rung is the one shown.
        mvc.perform(authed(get("/occ/v2/IN-WEB/basestores/IN-WEB")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveryModes.deliveryModes[0].code").value("standard"))
            .andExpect(jsonPath("$.deliveryModes.deliveryModes[0].name")
                .value("Standard Delivery"))
            .andExpect(jsonPath("$.deliveryModes.deliveryModes[0].deliveryCost.formattedValue")
                .value("₹99"));
    }

    @Test
    @DisplayName("points of service list shops, not distribution centres")
    void base_store_points_of_service() throws Exception {
        mvc.perform(authed(get("/occ/v2/IN-WEB/basestores/IN-WEB")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pointsOfService.length()").value(1))
            .andExpect(jsonPath("$.pointsOfService[0].name").value("KOL-PARK"))
            .andExpect(jsonPath("$.pointsOfService[0].address.town").value("Kolkata"))
            .andExpect(jsonPath("$.pointsOfService[0].geoPoint.latitude").value(22.5535));
    }

    @Test
    @DisplayName("a store belonging to another site is not served")
    void base_store_must_belong_to_the_site() throws Exception {
        UUID other = fixtures.store("UK-WEB");

        // Otherwise a caller reads one market's payment provider and collection
        // points through another market's URL.
        mvc.perform(authed(get("/occ/v2/IN-WEB/basestores/UK-WEB")))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("an unknown site is a 404 with no body")
    void unknown_base_site() throws Exception {
        mvc.perform(authed(get("/occ/v2/NOPE/basestores/NOPE")))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("the base store needs a token")
    void base_store_is_secured() throws Exception {
        mvc.perform(get("/occ/v2/IN-WEB/basestores/IN-WEB"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().string(""));
    }
}
