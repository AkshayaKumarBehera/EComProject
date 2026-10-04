package com.fashion.commerce.delivery.api;

import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.*;

/**
 * What a store's delivery methods are and what they cost — the delivery
 * module's read surface.
 *
 * <p>In {@code api} rather than {@code persistence}, and named a Directory
 * rather than a Repository, because other modules genuinely need it: sales
 * quotes delivery on a cart, and a repository is an implementation detail no
 * module may reach across for. Same shape as {@code StoreDirectory} and
 * {@code WarehouseDirectory}, for the same reason.
 *
 * <h2>The delivery threshold ladder</h2>
 *
 * <p>A ladder row says "from this order value upward, delivery costs this much".
 * Free shipping is therefore just a row with cost 0 and a min_order_value — no
 * separate free-shipping flag, and no special case in the calculation.
 */
@Repository
public class DeliveryDirectory {

    private final JdbcTemplate jdbc;

    public DeliveryDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Rung(String modeCode, BigDecimal minOrderValue, BigDecimal cost) {}

    /**
     * The market override, as a clause every delivery read can share.
     *
     * <p>Written once because it encodes the three-state rule, and three copies
     * of a three-state rule is two chances to implement only two of the states:
     *
     * <ul>
     *   <li>no market supplied — the store's full set (the pre-market callers)</li>
     *   <li>a market with no override rows — inherits the store's set</li>
     *   <li>a market with rows — only the enabled ones</li>
     * </ul>
     *
     * <p>Has three {@code ?} placeholders, so every caller binds the market id
     * three times after its own arguments.
     */

    /**
     * Per-country shipping inside a store. Three parameters, all the country.
     *
     * <p>A country's own ladder replaces the store-wide one whole — it is used
     * only if one exists for that method and currency, so two ladders never
     * interleave into thresholds nobody configured. And a method switched off
     * for a country is excluded however it is priced.
     *
     * <p>A null country matches only the store-wide ladder and excludes nothing,
     * which is exactly the behaviour before countries existed.
     */
    private static final String COUNTRY_FILTER = """
           AND ( dc.country = CAST(? AS varchar)
              OR (dc.country IS NULL AND NOT EXISTS (
                    SELECT 1 FROM delivery_cost own
                     WHERE own.store_id = dc.store_id
                       AND own.delivery_mode_id = dc.delivery_mode_id
                       AND own.currency = dc.currency
                       AND own.country = CAST(? AS varchar))) )
           AND NOT EXISTS (SELECT 1 FROM store_delivery_mode_country off
                            WHERE off.store_id = dc.store_id AND off.delivery_mode_id = dm.id
                              AND off.country = CAST(? AS varchar) AND NOT off.offered)
        """;

    private static final String MARKET_FILTER = """
           AND ( CAST(? AS uuid) IS NULL
              OR NOT EXISTS (SELECT 1 FROM website_market_delivery_method any_row
                              WHERE any_row.website_market_id = CAST(? AS uuid))
              OR EXISTS (SELECT 1 FROM website_market_delivery_method pick
                          WHERE pick.website_market_id = CAST(? AS uuid)
                            AND pick.delivery_mode_id = dm.id AND pick.enabled) )
        """;


    /**
     * The applicable rung per mode: the highest {@code min_order_value} the
     * subtotal reaches. {@code DISTINCT ON} picks it in one pass rather than
     * fetching the whole ladder and filtering in Java.
     */
    public List<Rung> applicableRungs(UUID storeId, String currency, BigDecimal subtotal) {
        return applicableRungs(storeId, currency, subtotal, null);
    }

    /**
     * The same ladder, narrowed to what this market offers.
     *
     * <p>This is the checkout path. Filtering only {@link #storeModes} would let
     * a market's own delivery list govern what a site advertises while the
     * basket still quoted, and took, a method that market does not run.
     */
    public List<Rung> applicableRungs(UUID storeId, String currency, BigDecimal subtotal,
                                      UUID websiteMarketId) {
        return applicableRungs(storeId, currency, subtotal, websiteMarketId, null);
    }

    public List<Rung> applicableRungs(UUID storeId, String currency, BigDecimal subtotal,
                                      UUID websiteMarketId, String country) {
        Object[] args = new Object[] { storeId, currency, subtotal, country, country, country,
            websiteMarketId, websiteMarketId, websiteMarketId };
        return jdbc.query("""
            SELECT DISTINCT ON (dm.code)
                   dm.code AS mode_code, dc.min_order_value, dc.cost
              FROM delivery_cost dc
              JOIN delivery_mode dm ON dm.id = dc.delivery_mode_id
             WHERE dc.store_id = ? AND dc.currency = ? AND dm.active
               AND dc.min_order_value <= ?
            """ + COUNTRY_FILTER + MARKET_FILTER + """
             ORDER BY dm.code, dc.min_order_value DESC
            """,
            (rs, n) -> new Rung(rs.getString("mode_code"),
                rs.getBigDecimal("min_order_value"), rs.getBigDecimal("cost")),
            args);
    }

    /**
     * The bottom rung per mode: what this mode charges a cart that reaches no
     * threshold at all. That is the number a struck-through "was" price refers
     * to, so it is read from the ladder rather than assumed by the caller.
     */
    public Map<String, BigDecimal> baseCosts(UUID storeId, String currency) {
        return baseCosts(storeId, currency, null);
    }

    public Map<String, BigDecimal> baseCosts(UUID storeId, String currency, String country) {
        Map<String, BigDecimal> costs = new HashMap<>();
        jdbc.query("""
            SELECT DISTINCT ON (dm.code) dm.code AS mode_code, dc.cost
              FROM delivery_cost dc
              JOIN delivery_mode dm ON dm.id = dc.delivery_mode_id
             WHERE dc.store_id = ? AND dc.currency = ? AND dm.active
            """ + COUNTRY_FILTER + """
             ORDER BY dm.code, dc.min_order_value ASC
            """,
            rs -> { costs.put(rs.getString("mode_code"), rs.getBigDecimal("cost")); },
            storeId, currency, country, country, country);
        return costs;
    }

    /** Working days from dispatch to delivery, per mode. */
    public Map<String, Integer> leadTimes() {
        Map<String, Integer> days = new HashMap<>();
        jdbc.query("SELECT code, lead_time_days FROM delivery_mode WHERE active",
            rs -> { days.put(rs.getString("code"), rs.getInt("lead_time_days")); });
        return days;
    }

    /** The cheapest rung above the current subtotal — powers "spend ₹X more for free delivery". */
    public Optional<BigDecimal> nextFreeThreshold(UUID storeId, String currency,
                                                  String modeCode, BigDecimal subtotal) {
        return nextFreeThreshold(storeId, currency, modeCode, subtotal, null);
    }

    public Optional<BigDecimal> nextFreeThreshold(UUID storeId, String currency,
                                                  String modeCode, BigDecimal subtotal,
                                                  String country) {
        return jdbc.queryForList("""
            SELECT dc.min_order_value
              FROM delivery_cost dc
              JOIN delivery_mode dm ON dm.id = dc.delivery_mode_id
             WHERE dc.store_id = ? AND dc.currency = ? AND dm.code = ?
               AND dc.cost = 0 AND dc.min_order_value > ?
            """ + COUNTRY_FILTER + """
             ORDER BY dc.min_order_value ASC LIMIT 1
            """, BigDecimal.class, storeId, currency, modeCode, subtotal, country, country, country)
            .stream().findFirst();
    }

    public boolean storeOffers(UUID storeId, String currency, String modeCode) {
        return storeOffers(storeId, currency, modeCode, null);
    }

    /**
     * Whether this market — not merely this store — offers the mode.
     *
     * <p>The check behind "choose a delivery method", so it has to apply the same
     * narrowing the list did. A mode hidden from the list but accepted by the
     * write is the oldest shape of authorisation bug there is: the customer
     * never sees it, and anyone posting the code directly gets it anyway.
     */
    public boolean storeOffers(UUID storeId, String currency, String modeCode,
                               UUID websiteMarketId) {
        return storeOffers(storeId, currency, modeCode, websiteMarketId, null);
    }

    public boolean storeOffers(UUID storeId, String currency, String modeCode,
                               UUID websiteMarketId, String country) {
        Object[] args = new Object[] { storeId, currency, modeCode, country, country, country,
            websiteMarketId, websiteMarketId, websiteMarketId };
        Integer n = jdbc.queryForObject("""
            SELECT count(*) FROM delivery_cost dc
              JOIN delivery_mode dm ON dm.id = dc.delivery_mode_id
             WHERE dc.store_id = ? AND dc.currency = ? AND dm.code = ? AND dm.active
            """ + COUNTRY_FILTER + MARKET_FILTER, Integer.class, args);
        return n != null && n > 0;
    }

    /**
     * Cash on delivery as it applies to one cart.
     *
     * @param currency the currency {@code surcharge} and {@code maxOrderValue} are in —
     *        always the store's home currency, because that is the only one they
     *        were entered in.
     * @param reason why COD is off for this cart, or null when it is on.
     */
    public record CodPolicy(boolean enabled, BigDecimal surcharge, BigDecimal maxOrderValue,
                            String currency, String reason) {

        /** The cap as a customer reads it: "10,000 INR", not "10000.0000". */
        public String maxOrderValueLabel() {
            if (maxOrderValue == null) return null;
            String amount = new java.text.DecimalFormat("#,##0.##",
                java.text.DecimalFormatSymbols.getInstance(java.util.Locale.ENGLISH))
                .format(maxOrderValue);
            return currency == null ? amount : amount + " " + currency;
        }
    }

    /** The store's own policy, before any cart has a currency or country. */
    public CodPolicy codPolicy(UUID storeId) {
        return codPolicy(storeId, null, null);
    }

    /**
     * Whether a cart in this currency, delivering to this country, may pay cash.
     *
     * <p>The surcharge and cap are single numbers with no currency of their own,
     * entered in the store's home currency. Applied to a euro cart, ₹49 became
     * €49. And cash is collected by a domestic courier, so a parcel abroad cannot
     * be paid for on the doorstep at all. COD is therefore only on when the cart
     * is in the store's currency <em>and</em> its home country; a null currency
     * or country (a caller with no cart) is not restricted.
     */
    public CodPolicy codPolicy(UUID storeId, String currency, String country) {
        return jdbc.queryForObject("""
            SELECT cod_enabled, cod_surcharge, cod_max_order_value, default_currency, country
              FROM store WHERE id = ?
            """, (rs, n) -> {
                String homeCurrency = rs.getString("default_currency");
                String homeCountry = rs.getString("country");
                String reason = null;
                if (!rs.getBoolean("cod_enabled")) {
                    reason = "Cash on delivery is not offered by this store";
                } else if (country != null && !country.equalsIgnoreCase(homeCountry)) {
                    reason = "Cash on delivery is only available for delivery within %s"
                        .formatted(java.util.Locale.of("", homeCountry)
                            .getDisplayCountry(java.util.Locale.ENGLISH));
                } else if (currency != null && !currency.equalsIgnoreCase(homeCurrency)) {
                    reason = "Cash on delivery is only available when paying in %s"
                        .formatted(homeCurrency);
                }
                return new CodPolicy(reason == null, rs.getBigDecimal("cod_surcharge"),
                    rs.getBigDecimal("cod_max_order_value"), homeCurrency, reason);
            }, storeId);
    }

    /**
     * The modes a store offers, at their entry price.
     *
     * <p>{@code DISTINCT ON} takes the bottom rung per mode — the cost with no
     * threshold met — because that is the number a site-configuration answer
     * means by "delivery from".
     */
    public List<DeliveryMode> storeModes(UUID storeId) {
        return storeModes(storeId, null);
    }

    /**
     * The delivery methods this market offers, which may be fewer than the store's.
     *
     * <p>Three states, as every other market override: no market offers the
     * store's full set, a market with no override rows inherits it, and a market
     * with rows offers only those. India running COD and the US not is the case
     * this exists for — and a market cannot add a method the store has no
     * contract for, because the ladder it would be priced from does not exist.
     */
    public List<DeliveryMode> storeModes(UUID storeId, UUID websiteMarketId) {
        return storeModes(storeId, websiteMarketId, null);
    }

    public List<DeliveryMode> storeModes(UUID storeId, UUID websiteMarketId, String country) {
        return jdbc.query("""
            SELECT DISTINCT ON (dm.code)
                   dm.code, dm.lead_time_days, dc.cost, dc.currency,
                   COALESCE(dmt.name, dm.code) AS name, dmt.description
              FROM delivery_cost dc
              JOIN delivery_mode dm ON dm.id = dc.delivery_mode_id
              LEFT JOIN delivery_mode_translation dmt
                     ON dmt.delivery_mode_id = dm.id AND dmt.locale = 'en-IN'
             WHERE dc.store_id = ? AND dm.active
            """ + COUNTRY_FILTER + MARKET_FILTER + """
             ORDER BY dm.code, dc.min_order_value ASC
            """,
            (rs, n) -> new DeliveryMode(rs.getString("code"),
                rs.getString("name"), rs.getString("description"),
                rs.getBigDecimal("cost"), rs.getString("currency"),
                rs.getInt("lead_time_days")),
            storeId, country, country, country, websiteMarketId, websiteMarketId, websiteMarketId);
    }
}
