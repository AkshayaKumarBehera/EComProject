package com.fashion.commerce.store.domain;

import com.fashion.commerce.store.api.MarketResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultMarketResolver implements MarketResolver {

    private final JdbcTemplate jdbc;

    DefaultMarketResolver(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public Optional<MarketRef> resolve(UUID websiteId, MarketCandidates candidates) {
        if (websiteId == null) return Optional.empty();
        MarketCandidates supplied = candidates == null ? MarketCandidates.NONE : candidates;

        // Each candidate is looked up *within this website*, so a market code
        // belonging to a different website cannot be reached by naming it. That
        // is the whole validation: it is not enough for the market to exist.
        for (String candidate : supplied.inPrecedenceOrder()) {
            Optional<MarketRef> match = byCode(websiteId, candidate);
            if (match.isPresent()) return match;
        }
        return defaultMarket(websiteId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MarketRef> availableMarkets(UUID websiteId) {
        return jdbc.query(liveMarkets() + " ORDER BY wm.is_default DESC, m.code", mapper(), websiteId);
    }

    private Optional<MarketRef> byCode(UUID websiteId, String marketCode) {
        return jdbc.query(liveMarkets() + " AND lower(m.code) = lower(?) LIMIT 1",
            mapper(), websiteId, marketCode.trim()).stream().findFirst();
    }

    private Optional<MarketRef> defaultMarket(UUID websiteId) {
        return jdbc.query(liveMarkets() + " AND wm.is_default LIMIT 1", mapper(), websiteId)
            .stream().findFirst();
    }

    /**
     * Every level must be live, not just the market row.
     *
     * <p>An active WebsiteMarket pointing at an archived Market is a
     * configuration that outlived its subject; serving it would expose a market
     * somebody deliberately retired.
     */
    private static String liveMarkets() {
        return """
            SELECT wm.id AS website_market_id, m.id AS market_id, m.code, wm.is_default
              FROM website_market wm
              JOIN market  m ON m.id = wm.market_id
              JOIN website w ON w.id = wm.website_id
             WHERE wm.website_id = ?
               AND wm.status = 'ACTIVE' AND m.status = 'ACTIVE' AND w.status = 'ACTIVE'
            """;
    }

    private static org.springframework.jdbc.core.RowMapper<MarketRef> mapper() {
        return (rs, n) -> new MarketRef(rs.getObject("website_market_id", UUID.class),
            rs.getObject("market_id", UUID.class), rs.getString("code"),
            rs.getBoolean("is_default"));
    }
}
