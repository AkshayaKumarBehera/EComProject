package com.fashion.commerce.promotion.domain;

import com.fashion.commerce.promotion.api.CouponAdminService;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultCouponAdminService implements CouponAdminService {

    private final JdbcTemplate jdbc;

    DefaultCouponAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CouponView> listAll() {
        return jdbc.query("SELECT code FROM coupon ORDER BY created_at DESC", (rs, row) -> rs.getString("code"))
            .stream().map(this::mustFind).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CouponView> find(String code) {
        List<Row> rows = jdbc.query("""
            SELECT id, code, name, coupon_type, active, start_at, end_at,
                   max_total_redemptions, max_redemptions_per_customer
              FROM coupon WHERE code = ?
            """, this::mapRow, code);
        if (rows.isEmpty()) return Optional.empty();
        Row row = rows.getFirst();

        List<String> promotionCodes = jdbc.queryForList("""
            SELECT p.code FROM coupon_promotion cp
              JOIN promotion p ON p.id = cp.promotion_id
             WHERE cp.coupon_id = ? ORDER BY p.code
            """, String.class, row.id());
        Long redemptions = jdbc.queryForObject(
            "SELECT count(*) FROM coupon_redemption WHERE coupon_id = ?", Long.class, row.id());

        return Optional.of(new CouponView(row.code(), row.name(), row.couponType(), row.active(),
            row.startAt(), row.endAt(), row.maxTotalRedemptions(), row.maxRedemptionsPerCustomer(),
            promotionCodes, redemptions == null ? 0 : redemptions));
    }

    @Override
    @Transactional
    public CouponView create(String code, CouponDetails details) {
        String trimmed = code == null ? "" : code.trim();
        if (trimmed.isEmpty()) {
            throw BusinessException.badRequest("coupon.code_required", "A coupon code is required");
        }
        Integer taken = jdbc.queryForObject("SELECT count(*) FROM coupon WHERE code = ?", Integer.class, trimmed);
        if (taken != null && taken > 0) {
            throw BusinessException.conflict("coupon.code_taken",
                "A coupon with code " + trimmed + " already exists");
        }
        List<UUID> promotionIds = resolvePromotions(details.promotionCodes());

        UUID id = jdbc.queryForObject("""
            INSERT INTO coupon (code, name, coupon_type, active, start_at, end_at,
                                max_total_redemptions, max_redemptions_per_customer)
            VALUES (?, ?, 'SINGLE_CODE', ?, ?, ?, ?, ?)
            RETURNING id
            """, UUID.class, trimmed, details.name(), details.active(),
            ts(details.startAt()), ts(details.endAt()),
            details.maxTotalRedemptions(), details.maxRedemptionsPerCustomer());

        linkPromotions(id, promotionIds);

        return new CouponView(trimmed, details.name(), "SINGLE_CODE", details.active(),
            details.startAt(), details.endAt(), details.maxTotalRedemptions(),
            details.maxRedemptionsPerCustomer(), details.promotionCodes(), 0);
    }

    @Override
    @Transactional
    public void update(String code, CouponDetails details) {
        UUID id = requireCouponId(code);
        List<UUID> promotionIds = resolvePromotions(details.promotionCodes());

        jdbc.update("""
            UPDATE coupon
               SET name = ?, active = ?, start_at = ?, end_at = ?,
                   max_total_redemptions = ?, max_redemptions_per_customer = ?, updated_at = now()
             WHERE id = ?
            """, details.name(), details.active(), ts(details.startAt()), ts(details.endAt()),
            details.maxTotalRedemptions(), details.maxRedemptionsPerCustomer(), id);

        jdbc.update("DELETE FROM coupon_promotion WHERE coupon_id = ?", id);
        linkPromotions(id, promotionIds);
    }

    @Override
    @Transactional
    public void activate(String code) {
        UUID id = requireCouponId(code);
        jdbc.update("UPDATE coupon SET active = true, updated_at = now() WHERE id = ?", id);
    }

    @Override
    @Transactional
    public void deactivate(String code) {
        UUID id = requireCouponId(code);
        jdbc.update("UPDATE coupon SET active = false, updated_at = now() WHERE id = ?", id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RedemptionRow> redemptionReport(Instant from, Instant to) {
        return jdbc.query("""
            SELECT c.code, p.code, count(*)
              FROM coupon_redemption cr
              JOIN coupon c ON c.id = cr.coupon_id
              LEFT JOIN coupon_promotion cp ON cp.coupon_id = c.id
              LEFT JOIN promotion p ON p.id = cp.promotion_id
             WHERE cr.redeemed_at >= ? AND cr.redeemed_at < ?
             GROUP BY c.code, p.code
             ORDER BY count(*) DESC
            """, (rs, row) -> new RedemptionRow(rs.getString(1), rs.getString(2), rs.getLong(3)),
            ts(from), ts(to));
    }

    // ------------------------------------------------------------- helpers

    private CouponView mustFind(String code) {
        return find(code).orElseThrow(() -> BusinessException.notFound("Coupon", code));
    }

    private UUID requireCouponId(String code) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM coupon WHERE code = ?", UUID.class, code);
        if (ids.isEmpty()) throw BusinessException.notFound("Coupon", code);
        return ids.getFirst();
    }

    private List<UUID> resolvePromotions(List<String> promotionCodes) {
        return (promotionCodes == null ? List.<String>of() : promotionCodes).stream()
            .map(promotionCode -> {
                List<UUID> ids = jdbc.queryForList(
                    "SELECT id FROM promotion WHERE code = ?", UUID.class, promotionCode);
                if (ids.isEmpty()) throw BusinessException.notFound("Promotion", promotionCode);
                return ids.getFirst();
            })
            .toList();
    }

    private void linkPromotions(UUID couponId, List<UUID> promotionIds) {
        for (UUID promotionId : promotionIds) {
            jdbc.update("INSERT INTO coupon_promotion (coupon_id, promotion_id) VALUES (?, ?)",
                couponId, promotionId);
        }
    }

    private record Row(UUID id, String code, String name, String couponType, boolean active,
                       Instant startAt, Instant endAt, Integer maxTotalRedemptions,
                       Integer maxRedemptionsPerCustomer) {}

    private Row mapRow(ResultSet rs, int row) throws SQLException {
        return new Row(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
            rs.getString("coupon_type"), rs.getBoolean("active"),
            instant(rs, "start_at"), instant(rs, "end_at"),
            (Integer) rs.getObject("max_total_redemptions"),
            (Integer) rs.getObject("max_redemptions_per_customer"));
    }

    private static Timestamp ts(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
