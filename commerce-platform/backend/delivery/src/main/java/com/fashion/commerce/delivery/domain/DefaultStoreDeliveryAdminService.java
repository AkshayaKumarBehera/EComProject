package com.fashion.commerce.delivery.domain;

import com.fashion.commerce.delivery.api.StoreDeliveryAdminService;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
class DefaultStoreDeliveryAdminService implements StoreDeliveryAdminService {

    private static final Pattern COUNTRY = Pattern.compile("[A-Z]{2}");
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");

    private final JdbcTemplate jdbc;

    DefaultStoreDeliveryAdminService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public List<StoreCountry> countriesFor(UUID storeId) {
        // A market's own currency where the country comes from one; the store's
        // default otherwise. Market first, because that is what checkout prices in.
        return jdbc.query("""
            SELECT DISTINCT ON (country) country, currency, market_code FROM (
                SELECT mc.country_code AS country, m.default_currency AS currency,
                       m.code AS market_code
                  FROM website w
                  JOIN website_market wm ON wm.website_id = w.id
                  JOIN market m          ON m.id = wm.market_id
                  JOIN market_country mc ON mc.market_id = m.id
                 WHERE w.store_id = ?
                UNION ALL
                SELECT sdc.country, s.default_currency, NULL
                  FROM store_delivery_country sdc
                  JOIN store s ON s.id = sdc.store_id
                 WHERE sdc.store_id = ?
            ) x
            ORDER BY country, market_code NULLS LAST
            """,
            (rs, n) -> new StoreCountry(rs.getString("country"), rs.getString("currency"),
                rs.getString("market_code")),
            storeId, storeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CountryMethod> methodsFor(UUID storeId, String country, String currency) {
        String c = country(country);
        String cur = currency(currency);
        record Mode(UUID id, String code, String name, int leadTime, Boolean override) {}

        List<Mode> modes = jdbc.query("""
            SELECT dm.id, dm.code, dm.lead_time_days,
                   COALESCE(t.name, dm.code) AS name, o.offered
              FROM delivery_mode dm
              LEFT JOIN delivery_mode_translation t
                     ON t.delivery_mode_id = dm.id AND t.locale = 'en-IN'
              LEFT JOIN store_delivery_mode_country o
                     ON o.delivery_mode_id = dm.id AND o.store_id = ? AND o.country = ?
             WHERE dm.active
             ORDER BY dm.code
            """,
            (rs, n) -> new Mode(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getInt("lead_time_days"),
                (Boolean) rs.getObject("offered")),
            storeId, c);

        List<CountryMethod> out = new ArrayList<>();
        for (Mode m : modes) {
            List<Rung> own = rungs(storeId, m.id(), cur, c);
            List<Rung> storeWide = own.isEmpty() ? rungs(storeId, m.id(), cur, null) : List.of();
            List<Rung> effective = own.isEmpty() ? storeWide : own;
            String source = !own.isEmpty() ? "COUNTRY" : !storeWide.isEmpty() ? "STORE" : "NONE";
            String availability = m.override() == null ? "INHERIT"
                : m.override() ? "OFFERED" : "NOT_OFFERED";
            // Offered means checkout will show it: not switched off here, and
            // priced in this currency. An "offered" method with no price tiers
            // cannot actually be chosen, and saying otherwise would mislead.
            boolean offered = !Boolean.FALSE.equals(m.override()) && !effective.isEmpty();
            out.add(new CountryMethod(m.code(), m.name(), m.leadTime(), availability, offered,
                source, cur, effective));
        }
        return out;
    }

    private List<Rung> rungs(UUID storeId, UUID modeId, String currency, String country) {
        return jdbc.query("""
            SELECT min_order_value, cost FROM delivery_cost
             WHERE store_id = ? AND delivery_mode_id = ? AND currency = ?
               AND country IS NOT DISTINCT FROM ?
             ORDER BY min_order_value
            """,
            (rs, n) -> new Rung(rs.getBigDecimal("min_order_value"), rs.getBigDecimal("cost")),
            storeId, modeId, currency, country);
    }

    @Override
    @Transactional
    public void setAvailability(UUID storeId, String modeCode, String country, Boolean offered,
                                String actor) {
        UUID modeId = mode(modeCode);
        String c = country(country);
        if (offered == null) {
            jdbc.update("""
                DELETE FROM store_delivery_mode_country
                 WHERE store_id = ? AND delivery_mode_id = ? AND country = ?
                """, storeId, modeId, c);
            return;
        }
        jdbc.update("""
            INSERT INTO store_delivery_mode_country
                   (store_id, delivery_mode_id, country, offered, updated_by)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (store_id, delivery_mode_id, country)
            DO UPDATE SET offered = EXCLUDED.offered, updated_at = now(),
                          updated_by = EXCLUDED.updated_by
            """, storeId, modeId, c, offered, actor);
    }

    @Override
    @Transactional
    public void replaceRates(UUID storeId, String modeCode, String country, String currency,
                             List<Rung> rungs) {
        UUID modeId = mode(modeCode);
        String c = country(country);
        String cur = currency(currency);
        List<Rung> ladder = rungs == null ? List.of() : rungs;
        validate(ladder);

        jdbc.update("""
            DELETE FROM delivery_cost
             WHERE store_id = ? AND delivery_mode_id = ? AND currency = ? AND country = ?
            """, storeId, modeId, cur, c);
        for (Rung r : ladder) {
            jdbc.update("""
                INSERT INTO delivery_cost
                       (delivery_mode_id, store_id, currency, country, min_order_value, cost)
                VALUES (?, ?, ?, ?, ?, ?)
                """, modeId, storeId, cur, c, r.minOrderValue(), r.cost());
        }
    }

    /**
     * A ladder has to start at zero. Without a tier from 0, a basket below the
     * lowest threshold has no applicable price at all, and the method quietly
     * disappears from checkout for small orders — which looks like a bug to the
     * shopper and like nothing at all to the operator who saved it.
     */
    private static void validate(List<Rung> ladder) {
        if (ladder.isEmpty()) return;
        Set<BigDecimal> seen = new HashSet<>();
        boolean startsAtZero = false;
        for (Rung r : ladder) {
            if (r.minOrderValue() == null || r.cost() == null) {
                throw BusinessException.unprocessable("delivery.rung_incomplete",
                    "Every tier needs both a from-amount and a cost.");
            }
            if (r.minOrderValue().signum() < 0 || r.cost().signum() < 0) {
                throw BusinessException.unprocessable("delivery.rung_negative",
                    "Neither a from-amount nor a cost can be negative.");
            }
            if (!seen.add(r.minOrderValue().stripTrailingZeros())) {
                throw BusinessException.unprocessable("delivery.rung_duplicate",
                    "Two tiers start at " + r.minOrderValue().toPlainString() + ".");
            }
            if (r.minOrderValue().signum() == 0) startsAtZero = true;
        }
        if (!startsAtZero) {
            throw BusinessException.unprocessable("delivery.rung_no_floor",
                "The first tier must start at 0, or orders below the lowest threshold "
                + "could not be shipped by this method at all.");
        }
    }

    private UUID mode(String code) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM delivery_mode WHERE code = ?", UUID.class, code);
        if (ids.isEmpty()) {
            throw BusinessException.notFound("delivery.mode_not_found", "No delivery method " + code);
        }
        return ids.get(0);
    }

    private static String country(String country) {
        String c = country == null ? "" : country.trim().toUpperCase();
        if (!COUNTRY.matcher(c).matches()) {
            throw BusinessException.badRequest("delivery.invalid_country",
                "'" + country + "' is not a two-letter country code.");
        }
        return c;
    }

    private static String currency(String currency) {
        String c = currency == null ? "" : currency.trim().toUpperCase();
        if (!CURRENCY.matcher(c).matches()) {
            throw BusinessException.badRequest("delivery.invalid_currency",
                "'" + currency + "' is not a three-letter currency code.");
        }
        return c;
    }
}
