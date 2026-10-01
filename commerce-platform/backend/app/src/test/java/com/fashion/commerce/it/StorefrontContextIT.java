package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The storefront's own view of the commerce context: what it may read, what it
 * may change, and — mostly — what it may not.
 *
 * <p>These are §43's rules seen from the outside. A shopper names a market, a
 * currency and a language on every one of these calls; none of them is a
 * command, and the tests that matter here are the refusals.
 */
@AutoConfigureMockMvc
class StorefrontContextIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    static final String HOST = "sf-context.example.com";

    UUID storeId;
    UUID websiteId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("SF-CTX-STORE");
        jdbc.update("INSERT INTO currency (code) VALUES ('GBP') ON CONFLICT DO NOTHING");

        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                                 default_currency, default_locale)
            VALUES (?, 'SF-CTX-WEB', 'Context Web', ?, 'https://' || ?, 'IN', 'ACTIVE', NULL, NULL)
            RETURNING id
            """, UUID.class, storeId, HOST, HOST);

        market("SFC-IN", "IN", "INR", true);
        market("SFC-UK", "GB", "GBP", false);
    }

    private void market(String code, String country, String currency, boolean isDefault) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code + " Market", country, code.toLowerCase());
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,?,true)",
            marketId, country);
        UUID websiteMarketId = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default, default_currency)
            VALUES (?, ?, 'ACTIVE', ?, ?) RETURNING id
            """, UUID.class, websiteId, marketId, isDefault, currency);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, ?, true, true)
            """, websiteMarketId, currency);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, websiteMarketId);
    }

    @Test
    @DisplayName("the storefront reads its market, its currency and everything on offer")
    void reads_the_resolved_context() throws Exception {
        mvc.perform(get("/storefront/v1/context").header("Host", HOST))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.marketCode").value("SFC-IN"))
            .andExpect(jsonPath("$.marketUrlPrefix").value("sfc-in"))
            .andExpect(jsonPath("$.currency").value("INR"))
            .andExpect(jsonPath("$.country").value("IN"))
            // Both markets are offered, so the switcher has something to show.
            .andExpect(jsonPath("$.markets.length()").value(2))
            // And it knows the header names, rather than the client hard-coding them.
            .andExpect(jsonPath("$.headers.market").value("X-Market"))
            .andExpect(jsonPath("$.headers.country").value("X-Country"));
    }

    @Test
    @DisplayName("a chosen market decides the currency, and the choice travels on a header")
    void market_selection_reprices_the_context() throws Exception {
        mvc.perform(get("/storefront/v1/context")
                // URLs carry the stable, operator-configured prefix rather than
                // requiring the public path to equal an internal market code.
                .header("Host", HOST).header("X-Market", "sfc-uk")
                .header("X-Country", "GB"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.marketCode").value("SFC-UK"))
            .andExpect(jsonPath("$.currency").value("GBP"))
            .andExpect(jsonPath("$.country").value("GB"));
    }

    @Test
    @DisplayName("the URL country chooses its market even when a saved market names another country")
    void country_selection_resolves_the_market() throws Exception {
        mvc.perform(get("/storefront/v1/context")
                .header("Host", HOST)
                .header("X-Country", "GB")
                // A previous visit selected India. The shared /gb/... URL is
                // authoritative and must not silently remain in that market.
                .header("X-Market", "SFC-IN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.marketCode").value("SFC-UK"))
            .andExpect(jsonPath("$.country").value("GB"))
            .andExpect(jsonPath("$.currency").value("GBP"));
    }

    @Test
    @DisplayName("a market belonging to another website cannot be reached by naming it")
    void a_foreign_market_is_refused() throws Exception {
        UUID otherStore = fixtures.store("SF-CTX-OTHER");
        UUID otherWebsite = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'SF-CTX-OTHER-WEB', 'Other', 'other-sf-ctx.example.com',
                    'https://other-sf-ctx.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, otherStore);
        UUID foreignMarket = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('SFC-FOREIGN', 'Foreign', 'ACTIVE', 'US', 'NONE', 'sfc-foreign') RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', true)
            """, otherWebsite, foreignMarket);

        // The body names a market that exists and is live — just not here. The
        // website comes from the Host, so naming it is not enough to reach it.
        mvc.perform(select(Map.of("marketCode", "SFC-FOREIGN")))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("context.market_unavailable"));
    }

    @Test
    @DisplayName("an unsupported currency is refused, not quietly ignored")
    void an_unsupported_currency_is_refused() throws Exception {
        // The resolver's own rule is to skip an unsupported preference. That is
        // right for a stale preference on a page load and wrong here: the shopper
        // just clicked it, and silence would look like the switcher is broken.
        mvc.perform(select(Map.of("marketCode", "SFC-IN", "currency", "JPY")))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("context.currency_unsupported"))
            // And it says what is on offer, so the storefront can correct itself.
            .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("INR")));
    }

    @Test
    @DisplayName("switching market returns the market that was actually applied")
    void selection_returns_the_applied_context() throws Exception {
        mvc.perform(select(Map.of("marketCode", "SFC-UK")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.context.marketCode").value("SFC-UK"))
            .andExpect(jsonPath("$.context.currency").value("GBP"))
            // No cart was named, so nothing was repriced — and the response says
            // so rather than implying a cart moved.
            .andExpect(jsonPath("$.cart").doesNotExist());
    }

    @Test
    @DisplayName("an unknown host resolves nothing at all")
    void an_unknown_host_is_refused() throws Exception {
        mvc.perform(get("/storefront/v1/context").header("Host", "forged.example.com"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("context.unresolved"));
    }

    @Test
    @DisplayName("naming a store resolves that store's market, so X-Store clients are not market-blind")
    void the_store_header_still_reaches_a_market() throws Exception {
        mvc.perform(get("/storefront/v1/context").header("X-Store", "SF-CTX-STORE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeCode").value("SF-CTX-STORE"))
            .andExpect(jsonPath("$.marketCode").value("SFC-IN"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
            select(Map<String, Object> body) throws Exception {
        // HashMap rather than Map.of because a null field is a meaningful
        // "leave it alone" here, and Map.of rejects nulls.
        return put("/storefront/v1/context")
            .header("Host", HOST)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new HashMap<>(body)));
    }
}
