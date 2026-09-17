package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.domain.ProductMarket;
import com.fashion.commerce.catalog.domain.ProductMarketId;
import com.fashion.commerce.catalog.persistence.ProductMarketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * §6's requirement: one product, three markets, different availability.
 *
 * <pre>
 *   Classic Linen Shirt   IN → ACTIVE
 *                         US → ACTIVE
 *                         GB → INACTIVE
 * </pre>
 *
 * <p>One product record throughout. Forking it per market would fork its copy,
 * media, reviews and taxonomy too, and they would drift within a season.
 */
class MarketAssortmentIT extends AbstractIntegrationTest {

    @Autowired ProductQueryService products;
    @Autowired ProductMarketRepository productMarkets;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID productId;
    UUID india;
    UUID usa;
    UUID uk;

    @BeforeEach
    void world() {
        storeId = fixtures.store("ASSORT-STORE");
        productId = fixtures.product("LINEN-SHIRT");
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) VALUES (?,?,true)",
            productId, storeId);

        india = market("AS-IN", "IN");
        usa   = market("AS-US", "US");
        uk    = market("AS-GB", "GB");
    }

    private UUID market(String code, String country) {
        return jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
    }

    private void withdraw(UUID marketId) {
        tx.executeWithoutResult(s -> {
            ProductMarket row = new ProductMarket(new ProductMarketId(productId, marketId));
            row.withdraw("merchandiser@example.com", Instant.now());
            productMarkets.save(row);
        });
    }

    @Test
    @DisplayName("one product, available in two markets and withdrawn in the third")
    void availability_differs_by_market() {
        withdraw(uk);

        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, india)).isPresent();
        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, usa)).isPresent();
        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, uk))
            .as("withdrawn in the UK reads as absent, not as present-but-unbuyable")
            .isEmpty();
    }

    @Test
    @DisplayName("a withdrawn product is indistinguishable from one that does not exist")
    void withdrawal_is_not_probeable() {
        withdraw(uk);

        // Both are Optional.empty(), so a caller cannot tell "exists but not sold
        // here" from "no such product" — which is what stops an unreleased style
        // being confirmed by probing a market that does not carry it.
        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, uk))
            .isEqualTo(products.findByCodeInMarket("NO-SUCH-CODE", storeId, uk));
    }

    @Test
    @DisplayName("a market row cannot publish something the store has not")
    void market_cannot_grant_availability() {
        UUID unpublished = fixtures.product("UNPUBLISHED-SHIRT");
        // Deliberately available in the market, but never published to the store.
        tx.executeWithoutResult(s ->
            productMarkets.save(new ProductMarket(new ProductMarketId(unpublished, india))));

        assertThat(products.findByCodeInMarket("UNPUBLISHED-SHIRT", storeId, india))
            .as("availability is store-visible AND NOT withdrawn — a market only ever subtracts")
            .isEmpty();
    }

    @Test
    @DisplayName("no market row means available, so existing catalogues are unaffected")
    void absence_means_available() {
        assertThat(productMarkets.findByIdMarketId(india)).isEmpty();
        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, india)).isPresent();
    }

    @Test
    @DisplayName("a null market resolves store-wide, as every caller meant before markets")
    void null_market_is_store_wide() {
        withdraw(uk);

        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, null))
            .as("the legacy path must keep meaning what it meant")
            .isPresent();
        assertThat(products.findByCodeInStore("LINEN-SHIRT", storeId)).isPresent();
    }

    @Test
    @DisplayName("bulk withdrawal lookup returns only what is actually withdrawn")
    void bulk_lookup_returns_withdrawals_only() {
        UUID other = fixtures.product("OTHER-SHIRT");
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) VALUES (?,?,true)",
            other, storeId);
        withdraw(uk);

        assertThat(products.withdrawnInMarket(uk, List.of(productId, other)))
            .containsExactly(productId);
        assertThat(products.withdrawnInMarket(india, List.of(productId, other)))
            .isEmpty();
        assertThat(products.withdrawnInMarket(null, List.of(productId)))
            .as("no market, nothing withdrawn")
            .isEmpty();
    }

    @Test
    @DisplayName("restoring a withdrawn product brings it back")
    void withdrawal_is_reversible() {
        withdraw(uk);
        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, uk)).isEmpty();

        tx.executeWithoutResult(s -> {
            ProductMarket row = productMarkets.findById(new ProductMarketId(productId, uk)).orElseThrow();
            row.restore();
            productMarkets.save(row);
        });

        assertThat(products.findByCodeInMarket("LINEN-SHIRT", storeId, uk)).isPresent();
    }
}
