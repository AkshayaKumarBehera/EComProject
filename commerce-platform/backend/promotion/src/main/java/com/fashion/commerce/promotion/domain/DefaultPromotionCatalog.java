package com.fashion.commerce.promotion.domain;

import com.fashion.commerce.promotion.api.PromotionCatalog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultPromotionCatalog implements PromotionCatalog {

    /**
     * Live means published, inside its window, and not hidden from display.
     * {@code exclude_from_display} exists for promotions that fire but are not
     * advertised — a staff discount should never appear on the offers page.
     */
    /**
     * Narrows a store's promotions to the ones this market runs.
     *
     * <p>Three states, and the middle one is the whole point:
     *
     * <ul>
     *   <li>no market — unchanged, every store promotion applies</li>
     *   <li>market with no override rows — inherits the store's promotions</li>
     *   <li>market with override rows — only those, and only while enabled</li>
     * </ul>
     *
     * <p>Assignment, never duplication: one promotion definition runs in many
     * markets. Copying a promotion per market would fork its rules, its
     * translations and its schedule, and they would drift apart — which is how
     * the same campaign ends up discounting different amounts in two countries
     * for no reason anybody chose.
     */
    private static final String IN_MARKET = """
           AND ( CAST(? AS uuid) IS NULL
              OR NOT EXISTS (SELECT 1 FROM website_market_promotion any_row
                              WHERE any_row.website_market_id = CAST(? AS uuid))
              OR EXISTS (SELECT 1 FROM website_market_promotion wmp
                          WHERE wmp.website_market_id = CAST(? AS uuid)
                            AND wmp.promotion_id = p.id AND wmp.enabled) )
        """;

    private static final String LIVE = """
        SELECT p.code, p.priority, p.start_at, p.end_at, p.status,
               t.name, t.description, t.fired_message, t.potential_message
          FROM promotion p
          JOIN promotion_store ps ON ps.promotion_id = p.id
          LEFT JOIN promotion_translation t
                 ON t.promotion_id = p.id AND t.locale = ?
         WHERE ps.store_id = ?
           AND p.status = 'PUBLISHED'
           AND NOT p.exclude_from_display
           AND (p.start_at IS NULL OR p.start_at <= now())
           AND (p.end_at   IS NULL OR p.end_at   >  now())
        """;

    private final JdbcTemplate jdbc;

    DefaultPromotionCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionView> published(UUID storeId, String type, String locale) {
        return publishedInMarket(storeId, null, type, locale);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionView> publishedInMarket(UUID storeId, UUID websiteMarketId,
                                                 String type, String locale) {
        String requested = type == null ? "all" : type.toLowerCase(Locale.ROOT);
        // Every action this platform implements is order-level, so a request for
        // product promotions has a real and empty answer rather than the order
        // list handed back under the wrong label.
        if ("product".equals(requested)) return List.of();

        return jdbc.query(LIVE + IN_MARKET + " ORDER BY p.priority DESC, p.code",
            DefaultPromotionCatalog::map, locale, storeId,
            websiteMarketId, websiteMarketId, websiteMarketId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PromotionView> byCode(UUID storeId, String code, String locale) {
        return byCodeInMarket(storeId, null, code, locale);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PromotionView> byCodeInMarket(UUID storeId, UUID websiteMarketId,
                                                  String code, String locale) {
        return jdbc.query(LIVE + IN_MARKET + " AND p.code = ?",
            DefaultPromotionCatalog::map, locale, storeId,
            websiteMarketId, websiteMarketId, websiteMarketId, code).stream().findFirst();
    }

    /**
     * The driver refuses timestamptz to Instant directly, so it goes via
     * Timestamp. Asking for Instant looks right and fails only at runtime.
     */
    private static java.time.Instant instant(ResultSet rs, String column) throws SQLException {
        java.sql.Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static PromotionView map(ResultSet rs, int row) throws SQLException {
        String code = rs.getString("code");
        return new PromotionView(code,
            // A promotion with no translation in this locale still has a code,
            // and showing the code beats showing null on a storefront tile.
            rs.getString("name") == null ? code : rs.getString("name"),
            rs.getString("description"),
            "orderPromotion",
            rs.getString("fired_message"),
            rs.getString("potential_message"),
            rs.getInt("priority"),
            instant(rs, "start_at"), instant(rs, "end_at"),
            true);
    }
}
