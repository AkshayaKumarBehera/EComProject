package com.fashion.commerce.search.persistence;

import com.fashion.commerce.pricing.api.ContextualPrice;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.UUID;

@Repository
public class SearchPriceProjectionRepository {
    private final JdbcTemplate jdbc;
    public SearchPriceProjectionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void replace(UUID productId, UUID storeId, UUID websiteMarketId, UUID marketId, String currency,
                        Collection<ContextualPrice> prices) {
        jdbc.update("""
            DELETE FROM search_price_projection
             WHERE product_id = ? AND store_id = ?
               AND website_market_id IS NOT DISTINCT FROM ?
               AND market_id IS NOT DISTINCT FROM ? AND currency = ?
            """, productId, storeId, websiteMarketId, marketId, currency);
        if (prices == null || prices.isEmpty()) return;

        BigDecimal from = prices.stream().map(p -> p.sellingPrice().amount())
            .min(Comparator.naturalOrder()).orElseThrow();
        BigDecimal to = prices.stream().map(p -> p.sellingPrice().amount())
            .max(Comparator.naturalOrder()).orElseThrow();
        BigDecimal mrp = prices.stream().map(p -> p.listPrice().amount())
            .max(Comparator.naturalOrder()).orElse(null);
        jdbc.update("""
            INSERT INTO search_price_projection
              (product_id, store_id, website_market_id, market_id, currency,
               price_from, price_to, highest_mrp)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """, productId, storeId, websiteMarketId, marketId, currency, from, to, mrp);
    }

    public void delete(UUID productId, UUID storeId) {
        jdbc.update("DELETE FROM search_price_projection WHERE product_id = ? AND store_id = ?",
            productId, storeId);
    }

    public void deleteAllFor(UUID productId) {
        jdbc.update("DELETE FROM search_price_projection WHERE product_id = ?", productId);
    }
}
