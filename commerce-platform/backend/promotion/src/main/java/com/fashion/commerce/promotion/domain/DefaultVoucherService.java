package com.fashion.commerce.promotion.domain;

import com.fashion.commerce.promotion.api.VoucherService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

@Service
class DefaultVoucherService implements VoucherService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    DefaultVoucherService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** A coupon with the promotion it activates. One row per coupon/promotion pair. */
    private record CouponRow(UUID couponId, String code, String name, boolean active,
                             Integer maxTotal, Integer maxPerCustomer,
                             boolean started, boolean expired,
                             JsonNode conditions, JsonNode actions) {}

    // ------------------------------------------------------------------ apply

    @Override
    @Transactional
    public VoucherView apply(UUID cartId, UUID storeId, UUID customerId,
                             String code, BigDecimal orderValue) {
        String trimmed = code == null ? "" : code.trim();
        if (trimmed.isEmpty()) {
            throw BusinessException.badRequest("voucher.code_required", "Enter a voucher code");
        }

        List<CouponRow> rows = load(storeId, trimmed);
        if (rows.isEmpty()) {
            // Deliberately the same message for "no such code" and "not for this
            // store": distinguishing them turns the endpoint into an oracle for
            // guessing live campaign codes.
            throw BusinessException.notFound("Voucher", trimmed);
        }
        CouponRow coupon = rows.getFirst();

        if (!coupon.active() || !coupon.started()) {
            throw BusinessException.unprocessable("voucher.not_active",
                "This voucher is not available");
        }
        if (coupon.expired()) {
            throw BusinessException.unprocessable("voucher.expired", "This voucher has expired");
        }
        if (alreadyApplied(cartId, trimmed)) {
            throw BusinessException.conflict("voucher.already_applied",
                "That voucher is already on this cart");
        }
        requireRedemptionsLeft(coupon, customerId);

        if (rows.stream().noneMatch(r -> PromotionRules.isEvaluable(r.conditions(), r.actions()))) {
            // The code is real but its promotion uses rules this platform cannot
            // run. Accepting it would show "applied" and take nothing off, which
            // reads as the shop reneging rather than as a limitation.
            throw BusinessException.unprocessable("voucher.unsupported",
                "This voucher cannot be applied here");
        }
        if (rows.stream().noneMatch(r -> PromotionRules.qualifies(r.conditions(), orderValue))) {
            throw BusinessException.unprocessable("voucher.not_qualified",
                "Your basket does not meet the conditions for this voucher");
        }

        jdbc.update("""
            INSERT INTO cart_coupon (cart_id, coupon_id, coupon_code) VALUES (?, ?, ?)
            ON CONFLICT (cart_id, coupon_code) DO NOTHING
            """, cartId, coupon.couponId(), trimmed);

        return view(coupon, rows, orderValue);
    }

    // ------------------------------------------------------------------ reads

    @Override
    @Transactional(readOnly = true)
    public List<VoucherView> applied(UUID cartId, BigDecimal orderValue) {
        List<String> codes = jdbc.queryForList(
            "SELECT coupon_code FROM cart_coupon WHERE cart_id = ? ORDER BY applied_at",
            String.class, cartId);

        List<VoucherView> views = new ArrayList<>();
        for (String code : codes) {
            List<CouponRow> rows = loadByCode(code);
            if (!rows.isEmpty()) views.add(view(rows.getFirst(), rows, orderValue));
        }
        return views;
    }

    @Override
    @Transactional
    public void remove(UUID cartId, String code) {
        int removed = jdbc.update(
            "DELETE FROM cart_coupon WHERE cart_id = ? AND coupon_code = ?", cartId, code);
        if (removed == 0) throw BusinessException.notFound("Voucher", code);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VoucherView> describe(UUID storeId, String code) {
        List<CouponRow> rows = load(storeId, code);
        return rows.isEmpty() ? Optional.empty()
            : Optional.of(view(rows.getFirst(), rows, null));
    }

    // --------------------------------------------------------------- discount

    @Override
    @Transactional(readOnly = true)
    public Discount discountFor(UUID cartId, UUID storeId, BigDecimal orderValue,
                                BigDecimal deliveryCost) {
        BigDecimal total = BigDecimal.ZERO;
        boolean freeDelivery = false;

        for (String code : jdbc.queryForList(
                "SELECT coupon_code FROM cart_coupon WHERE cart_id = ? ORDER BY applied_at",
                String.class, cartId)) {
            for (CouponRow row : loadByCode(code)) {
                // Re-checked every time, not trusted from when it was applied: a
                // "₹200 off over ₹999" voucher must stop discounting the moment
                // the customer removes an item and drops below the threshold.
                if (!PromotionRules.isEvaluable(row.conditions(), row.actions())) continue;
                if (!PromotionRules.qualifies(row.conditions(), orderValue)) continue;

                PromotionRules.Outcome outcome =
                    PromotionRules.apply(row.actions(), orderValue);
                total = total.add(outcome.amount());
                freeDelivery |= outcome.freeDelivery();
            }
        }
        if (total.compareTo(orderValue) > 0) total = orderValue;
        return new Discount(total, freeDelivery);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppliedPromotion> firedFor(UUID cartId, UUID storeId, BigDecimal orderValue) {
        List<AppliedPromotion> fired = new ArrayList<>();

        for (String code : jdbc.queryForList(
                "SELECT coupon_code FROM cart_coupon WHERE cart_id = ? ORDER BY applied_at",
                String.class, cartId)) {
            for (Map<String, Object> row : jdbc.queryForList("""
                    SELECT p.code AS promotion_code, p.conditions, p.actions,
                           t.fired_message
                      FROM coupon c
                      JOIN coupon_promotion cp ON cp.coupon_id = c.id
                      JOIN promotion p ON p.id = cp.promotion_id
                      LEFT JOIN promotion_translation t
                             ON t.promotion_id = p.id AND t.locale = 'en-IN'
                     WHERE lower(c.code) = lower(?) AND p.status = 'PUBLISHED'
                    """, code)) {
                JsonNode conditions = parse(text(row.get("conditions")));
                JsonNode actions = parse(text(row.get("actions")));
                if (!PromotionRules.isEvaluable(conditions, actions)) continue;
                if (!PromotionRules.qualifies(conditions, orderValue)) continue;

                PromotionRules.Outcome outcome = PromotionRules.apply(actions, orderValue);
                fired.add(new AppliedPromotion((String) row.get("promotion_code"),
                    (String) row.get("fired_message"), outcome.amount(), code));
            }
        }
        return fired;
    }

    // ----------------------------------------------------------------- detail

    private void requireRedemptionsLeft(CouponRow coupon, UUID customerId) {
        if (coupon.maxTotal() != null) {
            Integer used = jdbc.queryForObject(
                "SELECT count(*) FROM coupon_redemption WHERE coupon_id = ?",
                Integer.class, coupon.couponId());
            if (used != null && used >= coupon.maxTotal()) {
                throw BusinessException.unprocessable("voucher.exhausted",
                    "This voucher has been fully redeemed");
            }
        }
        if (coupon.maxPerCustomer() != null && customerId != null) {
            Integer mine = jdbc.queryForObject("""
                SELECT count(*) FROM coupon_redemption
                 WHERE coupon_id = ? AND customer_id = ?
                """, Integer.class, coupon.couponId(), customerId);
            if (mine != null && mine >= coupon.maxPerCustomer()) {
                throw BusinessException.unprocessable("voucher.already_used",
                    "You have already used this voucher");
            }
        }
    }

    private boolean alreadyApplied(UUID cartId, String code) {
        Integer n = jdbc.queryForObject(
            "SELECT count(*) FROM cart_coupon WHERE cart_id = ? AND coupon_code = ?",
            Integer.class, cartId, code);
        return n != null && n > 0;
    }

    private VoucherView view(CouponRow coupon, List<CouponRow> rows, BigDecimal orderValue) {
        BigDecimal value = BigDecimal.ZERO;
        boolean freeShipping = false;
        BigDecimal applied = BigDecimal.ZERO;

        for (CouponRow row : rows) {
            if (!PromotionRules.isEvaluable(row.conditions(), row.actions())) continue;
            PromotionRules.Outcome nominal = PromotionRules.apply(row.actions(),
                orderValue == null ? BigDecimal.ZERO : orderValue);
            freeShipping |= nominal.freeDelivery();
            if (orderValue != null && PromotionRules.qualifies(row.conditions(), orderValue)) {
                applied = applied.add(nominal.amount());
            }
            value = value.add(nominal.amount());
        }

        return new VoucherView(coupon.code(), coupon.name(), null, coupon.code(),
            value, describeValue(rows), freeShipping, applied);
    }

    /** The label a storefront prints: "10% off" rather than a bare number. */
    private String describeValue(List<CouponRow> rows) {
        for (CouponRow row : rows) {
            if (row.actions() == null || !row.actions().isArray()) continue;
            for (JsonNode action : row.actions()) {
                JsonNode type = action.get("type");
                if (type == null) continue;
                switch (type.asText()) {
                    case "PERCENTAGE_OFF_ORDER" -> {
                        JsonNode percent = action.get("percent");
                        if (percent != null) return percent.asText() + "% off";
                    }
                    case "AMOUNT_OFF_ORDER" -> {
                        JsonNode amount = action.get("amount");
                        if (amount != null) return "₹" + amount.asText() + " off";
                    }
                    case "FREE_DELIVERY" -> {
                        return "Free delivery";
                    }
                    default -> { }
                }
            }
        }
        return null;
    }

    /**
     * Same three states as the offers list: no market is unchanged, a market
     * with no override rows inherits the store's promotions, and a market with
     * rows runs only those. A coupon whose promotion this market does not run
     * must not discount a cart placed in it.
     */
    private static final String IN_MARKET = """
           AND ( CAST(? AS uuid) IS NULL
              OR NOT EXISTS (SELECT 1 FROM website_market_promotion any_row
                              WHERE any_row.website_market_id = CAST(? AS uuid))
              OR EXISTS (SELECT 1 FROM website_market_promotion wmp
                          WHERE wmp.website_market_id = CAST(? AS uuid)
                            AND wmp.promotion_id = p.id AND wmp.enabled) )
        """;

    private List<CouponRow> load(UUID storeId, String code) {
        return load(storeId, null, code);
    }

    private List<CouponRow> load(UUID storeId, UUID websiteMarketId, String code) {
        return jdbc.query("""
            SELECT c.id, c.code, c.name, c.active, c.max_total_redemptions,
                   c.max_redemptions_per_customer,
                   (c.start_at IS NULL OR c.start_at <= now()) AS started,
                   (c.end_at IS NOT NULL AND c.end_at <= now()) AS expired,
                   p.conditions, p.actions
              FROM coupon c
              JOIN coupon_promotion cp ON cp.coupon_id = c.id
              JOIN promotion p ON p.id = cp.promotion_id
              JOIN promotion_store ps ON ps.promotion_id = p.id AND ps.store_id = ?
             WHERE lower(c.code) = lower(?) AND p.status = 'PUBLISHED'
            """ + IN_MARKET, this::map, storeId, code,
            websiteMarketId, websiteMarketId, websiteMarketId);
    }

    private List<CouponRow> loadByCode(String code) {
        return jdbc.query("""
            SELECT c.id, c.code, c.name, c.active, c.max_total_redemptions,
                   c.max_redemptions_per_customer,
                   (c.start_at IS NULL OR c.start_at <= now()) AS started,
                   (c.end_at IS NOT NULL AND c.end_at <= now()) AS expired,
                   p.conditions, p.actions
              FROM coupon c
              JOIN coupon_promotion cp ON cp.coupon_id = c.id
              JOIN promotion p ON p.id = cp.promotion_id
             WHERE lower(c.code) = lower(?) AND p.status = 'PUBLISHED'
            """, this::map, code);
    }

    private CouponRow map(ResultSet rs, int row) throws SQLException {
        return new CouponRow(
            rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
            rs.getBoolean("active"),
            (Integer) rs.getObject("max_total_redemptions"),
            (Integer) rs.getObject("max_redemptions_per_customer"),
            rs.getBoolean("started"), rs.getBoolean("expired"),
            parse(rs.getString("conditions")), parse(rs.getString("actions")));
    }

    /** jsonb arrives as a PGobject from a Map-based query, not as a String. */
    private static String text(Object value) {
        return value == null ? null : value.toString();
    }

    private JsonNode parse(String raw) {
        try {
            return raw == null ? null : json.readTree(raw);
        } catch (Exception e) {
            // Malformed rule JSON makes the promotion unevaluable, which the
            // caller already handles — it must not fail the whole request.
            return null;
        }
    }
}
