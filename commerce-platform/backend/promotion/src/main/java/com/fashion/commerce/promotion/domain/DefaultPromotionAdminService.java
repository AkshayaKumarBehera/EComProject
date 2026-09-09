package com.fashion.commerce.promotion.domain;

import com.fashion.commerce.promotion.api.PromotionAdminService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultPromotionAdminService implements PromotionAdminService {

    private static final Set<String> LIVE_STATUSES = Set.of("PUBLISHED", "MODIFIED", "INACTIVE");
    private static final String LOCALE = "en-IN";

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    DefaultPromotionAdminService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionSummary> listAll() {
        return jdbc.query("""
            SELECT p.id, p.code, p.status, p.priority, p.start_at, p.end_at, t.name
              FROM promotion p
              LEFT JOIN promotion_translation t ON t.promotion_id = p.id AND t.locale = ?
             ORDER BY p.created_at DESC
            """, (rs, row) -> new PromotionSummary(
                rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name") == null ? rs.getString("code") : rs.getString("name"),
                rs.getString("status"), rs.getInt("priority"),
                instant(rs, "start_at"), instant(rs, "end_at")),
            LOCALE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionSummary> listByStore(UUID storeId) {
        return jdbc.query("""
            SELECT p.id, p.code, p.status, p.priority, p.start_at, p.end_at, t.name
              FROM promotion p
              JOIN promotion_store ps ON ps.promotion_id = p.id AND ps.store_id = ?
              LEFT JOIN promotion_translation t ON t.promotion_id = p.id AND t.locale = ?
             ORDER BY p.created_at DESC
            """, (rs, row) -> new PromotionSummary(
                rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name") == null ? rs.getString("code") : rs.getString("name"),
                rs.getString("status"), rs.getInt("priority"),
                instant(rs, "start_at"), instant(rs, "end_at")),
            storeId, LOCALE);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PromotionDetailView> find(String code) {
        List<PromotionDetailView> rows = jdbc.query("""
            SELECT p.id, p.code, p.status, p.priority, p.start_at, p.end_at,
                   p.exclude_from_display, p.conditions, p.actions,
                   t.name, t.description, t.fired_message, t.potential_message
              FROM promotion p
              LEFT JOIN promotion_translation t ON t.promotion_id = p.id AND t.locale = ?
             WHERE p.code = ?
            """, this::mapDetail, LOCALE, code);
        if (rows.isEmpty()) return Optional.empty();

        PromotionDetailView row = rows.getFirst();
        List<UUID> storeIds = jdbc.queryForList(
            "SELECT store_id FROM promotion_store WHERE promotion_id = ?", UUID.class, row.id());
        return Optional.of(new PromotionDetailView(row.id(), row.code(), row.name(), row.description(),
            row.firedMessage(), row.potentialMessage(), row.status(), row.priority(),
            row.startAt(), row.endAt(), row.excludeFromDisplay(), storeIds, row.mechanic()));
    }

    @Override
    @Transactional
    public PromotionSummary create(String code, PromotionDetails details) {
        String trimmed = requireCode(code);
        if (exists(trimmed)) {
            throw BusinessException.conflict("promotion.code_taken",
                "A promotion with code " + trimmed + " already exists");
        }
        String conditions = conditionsJson(details.mechanic());
        String actions = actionsJson(details.mechanic());

        UUID id = jdbc.queryForObject("""
            INSERT INTO promotion (code, status, priority, start_at, end_at, conditions, actions,
                                   exclude_from_display)
            VALUES (?, 'UNPUBLISHED', ?, ?, ?, ?::jsonb, ?::jsonb, ?)
            RETURNING id
            """, UUID.class, trimmed, details.priority(),
            ts(details.startAt()), ts(details.endAt()), conditions, actions,
            details.excludeFromDisplay());

        upsertTranslation(id, details);
        syncStores(id, details.storeIds());

        return new PromotionSummary(id, trimmed, details.name(), "UNPUBLISHED", details.priority(),
            details.startAt(), details.endAt());
    }

    @Override
    @Transactional
    public void update(String code, PromotionDetails details) {
        UUID id = requirePromotionId(code);
        String currentStatus = jdbc.queryForObject(
            "SELECT status FROM promotion WHERE id = ?", String.class, id);
        if ("ARCHIVED".equals(currentStatus)) {
            throw BusinessException.conflict("promotion.archived", "An archived promotion cannot be edited");
        }
        // Editing content that is currently live (or paused) takes it out of
        // evaluation until it is republished — see the interface Javadoc.
        String nextStatus = "UNPUBLISHED".equals(currentStatus) ? "UNPUBLISHED" : "MODIFIED";

        jdbc.update("""
            UPDATE promotion
               SET status = ?, priority = ?, start_at = ?, end_at = ?,
                   conditions = ?::jsonb, actions = ?::jsonb,
                   exclude_from_display = ?, updated_at = now()
             WHERE id = ?
            """, nextStatus, details.priority(), ts(details.startAt()), ts(details.endAt()),
            conditionsJson(details.mechanic()), actionsJson(details.mechanic()),
            details.excludeFromDisplay(), id);

        upsertTranslation(id, details);
        syncStores(id, details.storeIds());
    }

    @Override
    @Transactional
    public void publish(String code, String publishedBy) {
        UUID id = requirePromotionId(code);
        var row = jdbc.queryForMap(
            "SELECT status, conditions, actions FROM promotion WHERE id = ?", id);
        String status = (String) row.get("status");
        if (!Set.of("UNPUBLISHED", "MODIFIED", "INACTIVE").contains(status)) {
            throw BusinessException.conflict("promotion.cannot_publish",
                "A promotion in status " + status + " cannot be published");
        }

        Integer nextVersion = jdbc.queryForObject(
            "SELECT COALESCE(MAX(version), 0) + 1 FROM promotion_version WHERE promotion_id = ?",
            Integer.class, id);
        jdbc.update("""
            INSERT INTO promotion_version (promotion_id, version, conditions, actions, published_by)
            VALUES (?, ?, ?::jsonb, ?::jsonb, ?)
            """, id, nextVersion, text(row.get("conditions")), text(row.get("actions")), publishedBy);

        jdbc.update("""
            UPDATE promotion SET status = 'PUBLISHED', published_version = ?, updated_at = now()
             WHERE id = ?
            """, nextVersion, id);
    }

    @Override
    @Transactional
    public void deactivate(String code) {
        UUID id = requirePromotionId(code);
        int changed = jdbc.update("""
            UPDATE promotion SET status = 'INACTIVE', updated_at = now()
             WHERE id = ? AND status IN ('PUBLISHED', 'MODIFIED')
            """, id);
        if (changed == 0) {
            throw BusinessException.conflict("promotion.cannot_deactivate",
                "Only a live promotion can be deactivated");
        }
    }

    @Override
    @Transactional
    public void archive(String code) {
        UUID id = requirePromotionId(code);
        int changed = jdbc.update("""
            UPDATE promotion SET status = 'ARCHIVED', updated_at = now()
             WHERE id = ? AND status <> 'ARCHIVED'
            """, id);
        if (changed == 0) {
            throw BusinessException.conflict("promotion.already_archived", "Already archived");
        }
    }

    // ------------------------------------------------------------- helpers

    private String requireCode(String code) {
        String trimmed = code == null ? "" : code.trim();
        if (trimmed.isEmpty()) {
            throw BusinessException.badRequest("promotion.code_required", "A promotion code is required");
        }
        return trimmed;
    }

    private boolean exists(String code) {
        Integer n = jdbc.queryForObject(
            "SELECT count(*) FROM promotion WHERE code = ?", Integer.class, code);
        return n != null && n > 0;
    }

    private UUID requirePromotionId(String code) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM promotion WHERE code = ?", UUID.class, code);
        if (ids.isEmpty()) throw BusinessException.notFound("Promotion", code);
        return ids.getFirst();
    }

    private void upsertTranslation(UUID promotionId, PromotionDetails details) {
        jdbc.update("""
            INSERT INTO promotion_translation (promotion_id, locale, name, description,
                                               fired_message, potential_message)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (promotion_id, locale) DO UPDATE
               SET name = excluded.name, description = excluded.description,
                   fired_message = excluded.fired_message, potential_message = excluded.potential_message
            """, promotionId, LOCALE, details.name(), details.description(),
            details.firedMessage(), details.potentialMessage());
    }

    private void syncStores(UUID promotionId, List<UUID> storeIds) {
        jdbc.update("DELETE FROM promotion_store WHERE promotion_id = ?", promotionId);
        for (UUID storeId : storeIds == null ? List.<UUID>of() : storeIds) {
            jdbc.update("INSERT INTO promotion_store (promotion_id, store_id) VALUES (?, ?)",
                promotionId, storeId);
        }
    }

    private String conditionsJson(Mechanic mechanic) {
        ArrayNode array = json.createArrayNode();
        if (mechanic.minOrderValue() != null) {
            ObjectNode node = array.addObject();
            node.put("type", "MIN_ORDER_VALUE");
            node.put("amount", mechanic.minOrderValue());
        }
        return array.toString();
    }

    private String actionsJson(Mechanic mechanic) {
        ArrayNode array = json.createArrayNode();
        if (mechanic.percentOff() != null) {
            ObjectNode node = array.addObject();
            node.put("type", "PERCENTAGE_OFF_ORDER");
            node.put("percent", mechanic.percentOff());
            if (mechanic.percentOffCap() != null) node.put("maxDiscount", mechanic.percentOffCap());
        }
        if (mechanic.amountOff() != null) {
            ObjectNode node = array.addObject();
            node.put("type", "AMOUNT_OFF_ORDER");
            node.put("amount", mechanic.amountOff());
        }
        if (mechanic.freeDelivery()) {
            array.addObject().put("type", "FREE_DELIVERY");
        }
        if (array.isEmpty()) {
            throw BusinessException.badRequest("promotion.no_actions",
                "Choose at least one discount action");
        }
        return array.toString();
    }

    private Mechanic mechanic(JsonNode conditions, JsonNode actions) {
        BigDecimal minOrderValue = null;
        if (conditions != null && conditions.isArray()) {
            for (JsonNode condition : conditions) {
                if ("MIN_ORDER_VALUE".equals(nodeType(condition))) {
                    minOrderValue = decimal(condition, "amount");
                }
            }
        }
        BigDecimal percentOff = null, percentOffCap = null, amountOff = null;
        boolean freeDelivery = false;
        if (actions != null && actions.isArray()) {
            for (JsonNode action : actions) {
                switch (nodeType(action)) {
                    case "PERCENTAGE_OFF_ORDER" -> {
                        percentOff = decimal(action, "percent");
                        percentOffCap = decimal(action, "maxDiscount");
                    }
                    case "AMOUNT_OFF_ORDER" -> amountOff = decimal(action, "amount");
                    case "FREE_DELIVERY" -> freeDelivery = true;
                    default -> { }
                }
            }
        }
        return new Mechanic(minOrderValue, percentOff, percentOffCap, amountOff, freeDelivery);
    }

    private PromotionDetailView mapDetail(ResultSet rs, int row) throws SQLException {
        JsonNode conditions = parse(rs.getString("conditions"));
        JsonNode actions = parse(rs.getString("actions"));
        return new PromotionDetailView(rs.getObject("id", UUID.class), rs.getString("code"),
            rs.getString("name"), rs.getString("description"), rs.getString("fired_message"),
            rs.getString("potential_message"), rs.getString("status"), rs.getInt("priority"),
            instant(rs, "start_at"), instant(rs, "end_at"), rs.getBoolean("exclude_from_display"),
            List.of(), mechanic(conditions, actions));
    }

    private JsonNode parse(String raw) {
        try {
            return raw == null ? null : json.readTree(raw);
        } catch (Exception e) {
            return null;
        }
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }

    /** {@code JsonNode.toString()} re-serialises to JSON (quotes included) — this reads the plain text. */
    private static String nodeType(JsonNode node) {
        JsonNode type = node == null ? null : node.get("type");
        return type == null ? "" : type.asText();
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || !value.isNumber() ? null : value.decimalValue();
    }

    private static Timestamp ts(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
