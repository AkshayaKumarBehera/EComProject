package com.fashion.commerce.inventory.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import com.fashion.commerce.inventory.api.StockLocation;
import org.springframework.stereotype.Repository;

import java.util.*;

/**
 * Read-only projection over {@code warehouse}.
 *
 * <p>JDBC rather than a JPA entity on purpose: warehouse records are owned by
 * back-office configuration, and exposing a mutable entity here would invite
 * other modules to edit fulfilment topology as a side effect of taking an order.
 */
@Repository
public class WarehouseQueryRepository {

    private static final String COLUMNS = """
        w.id, w.code, w.name, w.warehouse_type, w.state_code, w.gst_registration_id,
        w.ships_orders, w.pickup_enabled, w.sourcing_enabled
        """;

    private final JdbcTemplate jdbc;

    public WarehouseQueryRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Row(UUID id, String code, String name, String type, String stateCode,
                      UUID gstRegistrationId, boolean shipsOrders, boolean pickupEnabled,
                      boolean sourcingEnabled) {}

    private static Row map(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new Row(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
            rs.getString("warehouse_type"), rs.getString("state_code"),
            rs.getObject("gst_registration_id", UUID.class),
            rs.getBoolean("ships_orders"), rs.getBoolean("pickup_enabled"),
            rs.getBoolean("sourcing_enabled"));
    }

    public Optional<Row> byId(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM warehouse w WHERE w.id = ?",
            WarehouseQueryRepository::map, id).stream().findFirst();
    }

    public Optional<Row> byCode(String code) {
        return jdbc.query("SELECT " + COLUMNS + " FROM warehouse w WHERE w.code = ?",
            WarehouseQueryRepository::map, code).stream().findFirst();
    }

    /**
     * Owned stock first, then 3PL, then drop-ship — and within each, DC before
     * dark store before retail store, each group by configured priority.
     *
     * <p>The ordering is the tier policy in SQL: a tier is exhausted before the
     * next is considered, rather than being blended into one score where a
     * nearby store could outrank a DC unpredictably.
     *
     * <p>Fulfilment mode leads warehouse type because it is the more expensive
     * distinction. Shipping from our own site costs a pick; shipping from a 3PL
     * costs a pick plus a per-parcel fee; drop-shipping surrenders the margin,
     * the delivery estimate and the packaging to someone else, and is the only
     * tier that can refuse an order outright after we have accepted it. Those
     * are ordered by cost of use, so the cheapest source that can fill an order
     * does.
     *
     * <p>Before this the ordering enumerated warehouse types alone and swept
     * everything else into {@code ELSE 3} — which is where 3PL sites landed, by
     * fallthrough rather than by anyone deciding they should be last.
     */
    public List<Row> sourcingCandidates(UUID storeId) {
        return sourcingCandidates(storeId, null);
    }

    /**
     * The same sourcing order, narrowed to the warehouses this market sources
     * from and re-ordered by its own priority.
     *
     * <p>Three states, as everywhere else: no market sources from every store
     * warehouse, a market with no override rows inherits the store's set, and a
     * market with rows sources only from those. A market can restrict its
     * parent's warehouses but never add one the store does not hold — the store
     * owns the stock, and sourcing from a warehouse it has no relationship with
     * would allocate inventory that cannot be picked.
     *
     * <p>{@code COALESCE(wmw.fulfillment_priority, sw.priority)} is what lets
     * India source Kolkata before Bangalore while the US sources New Jersey
     * first, from one set of warehouse records.
     */
    public List<Row> sourcingCandidates(UUID storeId, UUID websiteMarketId) {
        return jdbc.query("""
            SELECT %s
              FROM warehouse w
              JOIN store_warehouse sw ON sw.warehouse_id = w.id
              LEFT JOIN website_market_warehouse wmw
                     ON wmw.website_market_id = CAST(? AS uuid) AND wmw.warehouse_id = w.id
             WHERE sw.store_id = ?
               AND w.active
               AND w.sourcing_enabled
               AND w.ships_orders
               AND (w.sourcing_banned_until IS NULL OR w.sourcing_banned_until < now())
               AND ( CAST(? AS uuid) IS NULL
                  OR NOT EXISTS (SELECT 1 FROM website_market_warehouse any_row
                                  WHERE any_row.website_market_id = CAST(? AS uuid))
                  OR EXISTS (SELECT 1 FROM website_market_warehouse pick
                              WHERE pick.website_market_id = CAST(? AS uuid)
                                AND pick.warehouse_id = w.id AND pick.enabled) )
             ORDER BY CASE w.fulfilment_mode
                        WHEN 'OWNED_DC'         THEN 0
                        WHEN 'THIRD_PARTY_3PL'  THEN 1
                        WHEN 'DROP_SHIP_VENDOR' THEN 2
                        ELSE 3 END,
                      CASE w.warehouse_type
                        WHEN 'DISTRIBUTION_CENTER' THEN 0
                        WHEN 'DARK_STORE'          THEN 1
                        WHEN 'RETAIL_STORE'        THEN 2
                        ELSE 3 END,
                      COALESCE(wmw.fulfillment_priority, sw.priority) DESC,
                      w.sourcing_priority DESC, w.code
            """.formatted(COLUMNS), WarehouseQueryRepository::map,
            websiteMarketId, storeId, websiteMarketId, websiteMarketId, websiteMarketId);
    }

    /**
     * Collection points for a variant, nearest first when a position is given.
     *
     * <p>Distance is the haversine formula in SQL rather than a PostGIS call:
     * the catalogue of physical stores is small enough that an index would not
     * be reached anyway, and adding a spatial extension for a sort over dozens
     * of rows is a dependency bought for nothing.
     *
     * <p>Availability is clamped at zero per location before it is reported —
     * a store that has oversold shows as out of stock, not as a negative.
     */
    public List<StockLocation> collectionPoints(UUID variantId, UUID storeId,
                                                Double latitude, Double longitude) {
        return collectionPoints(variantId, storeId, null, latitude, longitude);
    }

    /** Collection points this market actually sources from. */
    public List<StockLocation> collectionPoints(UUID variantId, UUID storeId, UUID websiteMarketId,
                                                Double latitude, Double longitude) {
        boolean geo = latitude != null && longitude != null;
        String distance = geo
            ? """
              6371 * acos(LEAST(1, cos(radians(?)) * cos(radians(w.latitude))
                  * cos(radians(w.longitude) - radians(?))
                  + sin(radians(?)) * sin(radians(w.latitude))))
              """
            : "NULL";

        String sql = """
            SELECT w.id, w.code, COALESCE(w.display_name, w.name) AS display_name,
                   w.line1, w.line2, w.city, w.state, w.postal_code, w.country, w.phone,
                   w.latitude, w.longitude,
                   %s AS distance_km,
                   COALESCE(GREATEST(s.quantity_on_hand - s.quantity_reserved
                                     - s.safety_stock, 0), 0) AS available
              FROM warehouse w
              JOIN store_warehouse sw ON sw.warehouse_id = w.id AND sw.store_id = ?
              LEFT JOIN stock_level s ON s.warehouse_id = w.id AND s.variant_id = ?
             WHERE w.active AND w.pickup_enabled
               AND ( CAST(? AS uuid) IS NULL
                  OR NOT EXISTS (SELECT 1 FROM website_market_warehouse any_row
                                  WHERE any_row.website_market_id = CAST(? AS uuid))
                  OR EXISTS (SELECT 1 FROM website_market_warehouse pick
                              WHERE pick.website_market_id = CAST(? AS uuid)
                                AND pick.warehouse_id = w.id AND pick.enabled) )
            %s
             ORDER BY %s
            """.formatted(distance,
                geo ? " AND w.latitude IS NOT NULL AND w.longitude IS NOT NULL" : "",
                geo ? "distance_km ASC, w.code" : "w.sourcing_priority DESC, w.code");

        List<Object> params = new ArrayList<>();
        if (geo) { params.add(latitude); params.add(longitude); params.add(latitude); }
        params.add(storeId);
        params.add(variantId);
        // A market that restricts its warehouses restricts where a shopper can
        // collect too: offering a pickup point the market does not source from
        // sends someone to a shop that was never going to be sent the parcel.
        params.add(websiteMarketId);
        params.add(websiteMarketId);
        params.add(websiteMarketId);

        return jdbc.query(sql, (rs, n) -> {
            int available = rs.getInt("available");
            Double km = asDouble(rs.getBigDecimal("distance_km"));
            return new StockLocation(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("display_name"), rs.getString("line1"), rs.getString("line2"),
                rs.getString("city"), rs.getString("state"), rs.getString("postal_code"),
                rs.getString("country"), rs.getString("phone"),
                // NUMERIC columns arrive as BigDecimal, not Double — the cast
                // that assumed otherwise failed on every row that had a position.
                asDouble(rs.getBigDecimal("latitude")), asDouble(rs.getBigDecimal("longitude")),
                km == null ? null : Math.round(km * 10) / 10.0,
                available, StockLocation.statusFor(available));
        }, params.toArray());
    }

    /** One named collection point. Empty when it does not offer collection at all. */
    public Optional<StockLocation> collectionPoint(UUID variantId, String warehouseCode) {
        return jdbc.query("""
            SELECT w.id, w.code, COALESCE(w.display_name, w.name) AS display_name,
                   w.line1, w.line2, w.city, w.state, w.postal_code, w.country, w.phone,
                   w.latitude, w.longitude,
                   COALESCE(GREATEST(s.quantity_on_hand - s.quantity_reserved
                                     - s.safety_stock, 0), 0) AS available
              FROM warehouse w
              LEFT JOIN stock_level s ON s.warehouse_id = w.id AND s.variant_id = ?
             WHERE w.code = ? AND w.active AND w.pickup_enabled
            """, (rs, n) -> {
                int available = rs.getInt("available");
                return new StockLocation(rs.getObject("id", UUID.class), rs.getString("code"),
                    rs.getString("display_name"), rs.getString("line1"), rs.getString("line2"),
                    rs.getString("city"), rs.getString("state"), rs.getString("postal_code"),
                    rs.getString("country"), rs.getString("phone"),
                    asDouble(rs.getBigDecimal("latitude")), asDouble(rs.getBigDecimal("longitude")),
                    null, available, StockLocation.statusFor(available));
            }, variantId, warehouseCode).stream().findFirst();
    }

    private static Double asDouble(java.math.BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }
}
