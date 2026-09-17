package com.fashion.commerce.it;

import com.fashion.commerce.store.api.MarketAdminService;
import com.fashion.commerce.store.api.MarketAdminService.MarketCommand;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WebsiteMarketFoundationIT extends AbstractIntegrationTest {

    @Autowired MarketAdminService markets;
    @Autowired WebsiteMarketAdminService websiteMarkets;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void referenceData() {
        jdbc.update("INSERT INTO currency (code) VALUES ('USD'), ('GBP') ON CONFLICT DO NOTHING");
        jdbc.update("""
            INSERT INTO locale (code, name) VALUES
                ('en-US', 'English (United States)'), ('en-GB', 'English (United Kingdom)')
            ON CONFLICT DO NOTHING
            """);
    }

    @Test
    void the_same_website_can_have_india_usa_and_uk_markets() {
        UUID storeId = fixtures.store("GLOBAL-FASHION-STORE");
        UUID websiteId = website(storeId, "GLOBAL-WEB", "www.myfashion.test");

        var india = activeMarket("INDIA", "India", "IN", "INR", "en-IN");
        var usa = activeMarket("USA", "United States", "US", "USD", "en-US");
        var uk = activeMarket("UK", "United Kingdom", "GB", "GBP", "en-GB");

        var indiaAssignment = websiteMarkets.assign(websiteId, india.id());
        var usaAssignment = websiteMarkets.assign(websiteId, usa.id());
        var ukAssignment = websiteMarkets.assign(websiteId, uk.id());

        indiaAssignment = websiteMarkets.changeStatus(websiteId, indiaAssignment.id(),
            WebsiteMarketStatus.ACTIVE);
        usaAssignment = websiteMarkets.changeStatus(websiteId, usaAssignment.id(),
            WebsiteMarketStatus.ACTIVE);
        ukAssignment = websiteMarkets.changeStatus(websiteId, ukAssignment.id(),
            WebsiteMarketStatus.ACTIVE);
        indiaAssignment = websiteMarkets.setDefault(websiteId, indiaAssignment.id());

        assertThat(websiteMarkets.list(websiteId))
            .extracting(WebsiteMarketAdminService.WebsiteMarketView::marketCode)
            .containsExactlyInAnyOrder("INDIA", "USA", "UK");
        assertThat(indiaAssignment.isDefault()).isTrue();
        assertThat(usaAssignment.websiteId()).isEqualTo(websiteId);
        assertThat(ukAssignment.websiteId()).isEqualTo(websiteId);
    }

    @Test
    void one_market_can_contain_multiple_countries() {
        var northAmerica = markets.create("NORTH-AMERICA",
            new MarketCommand("North America", "US", "USD", "en-US", "America/New_York", 0));
        northAmerica = markets.addCountry(northAmerica.id(), "US", true);
        northAmerica = markets.addCountry(northAmerica.id(), "CA", false);
        northAmerica = markets.changeStatus(northAmerica.id(), MarketStatus.ACTIVE);

        assertThat(northAmerica.countries())
            .extracting(MarketAdminService.CountryView::countryCode)
            .containsExactly("CA", "US");
        assertThat(northAmerica.defaultCountry()).isEqualTo("US");
    }

    private MarketAdminService.MarketView activeMarket(String code, String name, String country,
                                                       String currency, String language) {
        var market = markets.create(code,
            new MarketCommand(name, country, currency, language, null, 0));
        market = markets.addCountry(market.id(), country, true);
        return markets.changeStatus(market.id(), MarketStatus.ACTIVE);
    }

    private UUID website(UUID storeId, String code, String domain) {
        return jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url,
                                 default_locale, default_currency, country)
            VALUES (?, ?, ?, ?, ?, 'en-IN', 'INR', 'IN') RETURNING id
            """, UUID.class, storeId, code, code, domain, "https://" + domain);
    }
}
