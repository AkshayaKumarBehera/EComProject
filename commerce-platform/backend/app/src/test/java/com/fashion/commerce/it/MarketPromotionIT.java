package com.fashion.commerce.it;

import com.fashion.commerce.promotion.api.PromotionCatalog;
import com.fashion.commerce.promotion.api.PromotionCatalog.PromotionView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * §17: one promotion definition, running in some markets and not others.
 *
 * <p>Assignment rather than duplication. Copying a promotion per market forks
 * its rules, its translations and its schedule, and they drift — which is how
 * the same campaign ends up discounting different amounts in two countries for
 * no reason anybody chose.
 *
 * <p>The three states are the feature: no market is unchanged, a market that
 * overrides nothing inherits the store's promotions, and a market that
 * overrides runs only what it lists.
 */
class MarketPromotionIT extends AbstractIntegrationTest {

    @Autowired PromotionCatalog promotions;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;
    UUID diwali;
    UUID clearance;
    UUID indiaWm;
    UUID ukWm;

    @BeforeEach
    void world() {
        storeId = fixtures.store("PROMO-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'PROMO-WEB', 'Promo Web', 'promo.example.com',
                    'https://promo.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);

        diwali = promotion("DIWALI", "Diwali Sale");
        clearance = promotion("CLEARANCE", "Clearance");

        indiaWm = websiteMarket("PRM-IN", "IN");
        ukWm = websiteMarket("PRM-GB", "GB");
    }

    /**
     * A published, displayable, store-assigned promotion.
     *
     * <p>The name lives in promotion_translation, not on the promotion itself —
     * a campaign is named per locale.
     */
    private UUID promotion(String code, String name) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO promotion (code, status, priority, exclude_from_display)
            VALUES (?, 'PUBLISHED', 10, false) RETURNING id
            """, UUID.class, code);
        jdbc.update("""
            INSERT INTO promotion_translation (promotion_id, locale, name)
            VALUES (?, 'en-IN', ?)
            """, id, name);
        jdbc.update("INSERT INTO promotion_store (promotion_id, store_id) VALUES (?,?)", id, storeId);
        return id;
    }

    private UUID websiteMarket(String code, String country) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
        return jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status)
            VALUES (?, ?, 'ACTIVE') RETURNING id
            """, UUID.class, websiteId, marketId);
    }

    private void runsInMarket(UUID websiteMarketId, UUID promotionId, boolean enabled) {
        jdbc.update("""
            INSERT INTO website_market_promotion (website_market_id, promotion_id, enabled)
            VALUES (?, ?, ?)
            """, websiteMarketId, promotionId, enabled);
    }

    @Test
    @DisplayName("a market that overrides nothing inherits the store's promotions")
    void no_override_inherits() {
        assertThat(promotions.publishedInMarket(storeId, indiaWm, "all", "en-IN"))
            .extracting(PromotionView::code)
            .as("absence means inherit, so adopting a market changes no campaign")
            .containsExactlyInAnyOrder("DIWALI", "CLEARANCE");
    }

    @Test
    @DisplayName("a market that overrides runs only what it lists")
    void override_narrows_to_its_own_list() {
        runsInMarket(indiaWm, diwali, true);

        assertThat(promotions.publishedInMarket(storeId, indiaWm, "all", "en-IN"))
            .extracting(PromotionView::code)
            .containsExactly("DIWALI");

        assertThat(promotions.publishedInMarket(storeId, ukWm, "all", "en-IN"))
            .extracting(PromotionView::code)
            .as("the UK overrides nothing, so it still inherits both")
            .containsExactlyInAnyOrder("DIWALI", "CLEARANCE");
    }

    @Test
    @DisplayName("a disabled assignment removes the promotion from that market only")
    void disabled_assignment_is_not_inheritance() {
        runsInMarket(ukWm, diwali, false);
        runsInMarket(ukWm, clearance, true);

        assertThat(promotions.publishedInMarket(storeId, ukWm, "all", "en-IN"))
            .extracting(PromotionView::code)
            .as("rows present but disabled is a decision, not an absence")
            .containsExactly("CLEARANCE");
    }

    @Test
    @DisplayName("one definition, two markets — not two promotions")
    void one_definition_many_markets() {
        runsInMarket(indiaWm, diwali, true);
        runsInMarket(ukWm, diwali, true);

        assertThat(promotions.byCodeInMarket(storeId, indiaWm, "DIWALI", "en-IN")).isPresent();
        assertThat(promotions.byCodeInMarket(storeId, ukWm, "DIWALI", "en-IN")).isPresent();

        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM promotion WHERE code = 'DIWALI'", Long.class))
            .as("assignment, never duplication")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("a promotion this market does not run is invisible by code too")
    void byCode_respects_the_market() {
        runsInMarket(indiaWm, diwali, true);

        assertThat(promotions.byCodeInMarket(storeId, indiaWm, "CLEARANCE", "en-IN"))
            .as("a promotion hidden from the offers page must not be reachable by naming it")
            .isEmpty();
    }

    @Test
    @DisplayName("a null market is unchanged, as before markets existed")
    void null_market_is_store_wide() {
        runsInMarket(indiaWm, diwali, true);

        assertThat(promotions.published(storeId, "all", "en-IN"))
            .extracting(PromotionView::code)
            .containsExactlyInAnyOrder("DIWALI", "CLEARANCE");
    }
}
