package com.fashion.commerce.it;

import com.fashion.commerce.user.api.OAuthTokenService;
import com.fashion.commerce.user.persistence.OAuthClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The OCC surface inside the market model.
 *
 * <p>OCC identifies its site in the URL rather than in {@code X-Store}, so no
 * commerce context bound for {@code /occ/**} at all: every one of those
 * endpoints resolved a store for itself and a market never. Carts created there
 * carried no market, which meant they were priced, stocked and discounted
 * outside the model the storefront's carts live in — two surfaces over one
 * catalogue disagreeing about what a shopper is buying.
 */
@AutoConfigureMockMvc
class OccMarketContextIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired OAuthClientRepository clients;
    @Autowired OAuthTokenService tokens;
    @Autowired PasswordEncoder passwords;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, websiteId, indiaWebsiteMarket, gulfWebsiteMarket;

    @BeforeEach
    void world() {
        storeId = fixtures.store("OCC-MKT");
        jdbc.update("INSERT INTO currency (code) VALUES ('AED') ON CONFLICT DO NOTHING");

        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                                 default_currency, default_locale)
            VALUES (?, 'OCC-MKT-WEB', 'Occ Web', 'occ-mkt.example.com',
                    'https://occ-mkt.example.com', 'IN', 'ACTIVE', NULL, NULL) RETURNING id
            """, UUID.class, storeId);

        indiaWebsiteMarket = market("OCC-IN", "IN", "INR", true);
        gulfWebsiteMarket = market("OCC-GULF", "AE", "AED", false);
    }

    private UUID market(String code, String country, String currency, boolean isDefault) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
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
        return websiteMarketId;
    }

    private String clientToken() {
        String id = "occ-market-it-client";
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode("s3cret-value"), "Test",
            Set.of("client_credentials"), Set.of("basic"))));
        return tokens.issue("client_credentials", id, "s3cret-value", null, null, null)
            .access_token();
    }

    /** Creates a guest cart through OCC itself, which is the path being tested. */
    private UUID occCart(String marketHeader) throws Exception {
        var request = post("/occ/v2/OCC-MKT/users/anonymous/carts")
            .header("Authorization", "Bearer " + clientToken())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}");
        if (marketHeader != null) request = request.header("X-Market", marketHeader);

        String body = mvc.perform(request).andExpect(status().is2xxSuccessful())
            .andReturn().getResponse().getContentAsString();
        // `code`, not `guid`: OCC's guid is the guest token, and the cart's own
        // identifier is the code.
        return UUID.fromString(new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(body).get("code").asText());
    }

    @Test
    @DisplayName("a cart created through OCC is bound to the site's market")
    void occ_carts_carry_the_market() throws Exception {
        UUID cartId = occCart(null);

        assertThat(jdbc.queryForObject(
            "SELECT website_market_id FROM cart WHERE id = ?", UUID.class, cartId))
            .as("an OCC cart with no market is priced outside the model every other cart uses")
            .isEqualTo(indiaWebsiteMarket);
    }

    @Test
    @DisplayName("X-Market selects the market on an OCC request too")
    void occ_honours_a_market_selection() throws Exception {
        UUID cartId = occCart("OCC-GULF");

        assertThat(jdbc.queryForObject(
            "SELECT website_market_id FROM cart WHERE id = ?", UUID.class, cartId))
            .isEqualTo(gulfWebsiteMarket);
        assertThat(jdbc.queryForObject(
            "SELECT country FROM cart WHERE id = ?", String.class, cartId))
            .isEqualTo("AE");
    }

    @Test
    @DisplayName("a market belonging to another site cannot be reached from an OCC URL")
    void a_foreign_market_is_not_reachable() throws Exception {
        UUID otherStore = fixtures.store("OCC-OTHER");
        UUID otherWebsite = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'OCC-OTHER-WEB', 'Other', 'occ-other.example.com',
                    'https://occ-other.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, otherStore);
        UUID foreign = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('OCC-FOREIGN', 'Foreign', 'ACTIVE', 'US', 'NONE', 'occ-foreign') RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', true)
            """, otherWebsite, foreign);
        evictCaches();

        // Naming a live market of a different site falls back to this site's
        // default rather than reaching it — the same rule the storefront applies,
        // now that both go through one resolver.
        UUID cartId = occCart("OCC-FOREIGN");

        assertThat(jdbc.queryForObject(
            "SELECT website_market_id FROM cart WHERE id = ?", UUID.class, cartId))
            .isEqualTo(indiaWebsiteMarket);
    }
}
