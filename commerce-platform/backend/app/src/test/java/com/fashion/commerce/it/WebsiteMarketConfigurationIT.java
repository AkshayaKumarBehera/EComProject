package com.fashion.commerce.it;

import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.Assignment;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.AssignmentView;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The override semantics the whole inheritance model rests on.
 *
 * <p>Three distinctions are load-bearing and easy to get wrong, so each has its
 * own test: no rows is not an empty set, a reset deletes rather than copies, and
 * a market narrows its website but never widens it.
 */
class WebsiteMarketConfigurationIT extends AbstractIntegrationTest {

    @Autowired WebsiteMarketConfigurationService configuration;
    @Autowired WebsiteMarketAdminService websiteMarkets;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID websiteId;
    UUID websiteMarketId;
    UUID warehouseA;
    UUID warehouseB;

    @BeforeEach
    void world() {
        UUID storeId = fixtures.store("IN-WM");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, default_locale,
                                 default_currency, country, status)
            VALUES (?, 'WM-WEB', 'Market Web', 'wm.example.com', 'https://wm.example.com',
                    'en-IN', 'INR', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);

        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, url_prefix, tax_regime)
            VALUES ('WM-INDIA', 'India', 'ACTIVE', 'wm-india', 'IN_GST') RETURNING id
            """, UUID.class);

        websiteMarketId = tx.execute(s -> websiteMarkets.assign(websiteId, marketId)).id();

        // Two warehouses on the store: the ceiling the market narrows.
        warehouseA = fixtures.warehouse("WM-WH-A");
        warehouseB = fixtures.warehouse("WM-WH-B");
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?, ?, 10)",
            storeId, warehouseA);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?, ?, 5)",
            storeId, warehouseB);
    }

    @Test
    @DisplayName("no override rows means inherit the website's set, not an empty set")
    void absent_override_inherits() {
        List<AssignmentView> inheritedView = configuration.warehouses(websiteId, websiteMarketId);

        assertThat(inheritedView).hasSize(2);
        assertThat(inheritedView).allMatch(AssignmentView::inherited);
        assertThat(inheritedView).allMatch(AssignmentView::enabled);
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM website_market_warehouse WHERE website_market_id = ?",
            Long.class, websiteMarketId))
            .as("inheriting writes nothing; the override table stays empty")
            .isZero();
    }

    @Test
    @DisplayName("rows present but disabled means deliberately offer none — a different state")
    void disabled_override_is_not_inheritance() {
        tx.executeWithoutResult(s -> configuration.setWarehouses(websiteId, websiteMarketId,
            List.of(new Assignment(warehouseA, false, 0))));

        List<AssignmentView> view = configuration.warehouses(websiteId, websiteMarketId);

        assertThat(view).hasSize(1);
        assertThat(view.get(0).inherited()).isFalse();
        assertThat(view.get(0).enabled()).isFalse();
    }

    @Test
    @DisplayName("a market narrows the website's set and keeps its own ordering")
    void override_narrows_and_orders() {
        tx.executeWithoutResult(s -> configuration.setWarehouses(websiteId, websiteMarketId,
            List.of(new Assignment(warehouseB, true, 99), new Assignment(warehouseA, true, 1))));

        List<AssignmentView> view = configuration.warehouses(websiteId, websiteMarketId);

        assertThat(view).extracting(AssignmentView::targetId)
            .as("fulfilment priority is descending, so B's 99 sources before A's 1")
            .containsExactly(warehouseB, warehouseA);
        assertThat(view).noneMatch(AssignmentView::inherited);
    }

    @Test
    @DisplayName("a market cannot add a warehouse the store does not have")
    void subset_rule_is_enforced_at_write_time() {
        UUID foreign = fixtures.warehouse("WM-WH-FOREIGN");   // never assigned to the store

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
                configuration.setWarehouses(websiteId, websiteMarketId,
                    List.of(new Assignment(foreign, true, 0)))))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("narrow");

        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM website_market_warehouse WHERE website_market_id = ?",
            Long.class, websiteMarketId))
            .as("a rejected write leaves no partial override behind")
            .isZero();
    }

    @Test
    @DisplayName("reset deletes the override rather than copying the website's values down")
    void reset_deletes_rather_than_copies() {
        tx.executeWithoutResult(s -> configuration.setWarehouses(websiteId, websiteMarketId,
            List.of(new Assignment(warehouseA, true, 0))));
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM website_market_warehouse WHERE website_market_id = ?",
            Long.class, websiteMarketId)).isEqualTo(1);

        tx.executeWithoutResult(s -> configuration.resetToWebsiteDefault(
            websiteId, websiteMarketId, WebsiteMarketConfigurationService.ConfigurationKind.WAREHOUSE));

        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM website_market_warehouse WHERE website_market_id = ?",
            Long.class, websiteMarketId))
            .as("copying the parent's values down would leave rows and stop tracking the website")
            .isZero();
        assertThat(configuration.warehouses(websiteId, websiteMarketId))
            .hasSize(2).allMatch(AssignmentView::inherited);
    }

    @Test
    @DisplayName("a website market from another website reads as absent, not as someone else's row")
    void cross_website_access_is_refused() {
        UUID otherStore = fixtures.store("IN-WM-OTHER");
        UUID otherWebsite = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, default_locale,
                                 default_currency, country, status)
            VALUES (?, 'WM-WEB-2', 'Other', 'wm2.example.com', 'https://wm2.example.com',
                    'en-IN', 'INR', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, otherStore);

        assertThatThrownBy(() -> configuration.warehouses(otherWebsite, websiteMarketId))
            .isInstanceOf(BusinessException.class);
    }
}
