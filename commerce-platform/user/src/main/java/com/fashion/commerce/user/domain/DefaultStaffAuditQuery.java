package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.StaffAuditQuery;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class DefaultStaffAuditQuery implements StaffAuditQuery {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    DefaultStaffAuditQuery(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public AuditPage search(String entityType, String entityId, String action, String staffEmail,
                            Instant from, Instant to, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();

        if (entityType != null && !entityType.isBlank()) {
            where.append(" AND entity_type = ?");
            params.add(entityType);
        }
        if (entityId != null && !entityId.isBlank()) {
            where.append(" AND entity_id = ?");
            params.add(entityId);
        }
        if (action != null && !action.isBlank()) {
            where.append(" AND action = ?");
            params.add(action);
        }
        if (staffEmail != null && !staffEmail.isBlank()) {
            where.append(" AND staff_email = ?");
            params.add(staffEmail);
        }
        if (from != null) {
            where.append(" AND created_at >= ?");
            params.add(Timestamp.from(from));
        }
        if (to != null) {
            where.append(" AND created_at < ?");
            params.add(Timestamp.from(to));
        }

        Long total = jdbc.queryForObject(
            "SELECT count(*) FROM staff_audit" + where, Long.class, params.toArray());

        int limit = Math.min(size <= 0 ? 50 : size, 200);
        int offset = Math.max(page, 0) * limit;
        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(limit);
        pageParams.add(offset);

        List<AuditEntryView> items = jdbc.query("""
            SELECT id, staff_user_id, staff_email, action, entity_type, entity_id, detail, created_at
              FROM staff_audit
            """ + where + " ORDER BY created_at DESC LIMIT ? OFFSET ?",
            this::map, pageParams.toArray());

        return new AuditPage(items, total == null ? 0 : total, page, limit);
    }

    private AuditEntryView map(ResultSet rs, int row) throws SQLException {
        return new AuditEntryView(
            rs.getObject("id", UUID.class),
            (UUID) rs.getObject("staff_user_id"),
            rs.getString("staff_email"),
            rs.getString("action"),
            rs.getString("entity_type"),
            rs.getString("entity_id"),
            detail(rs.getString("detail")),
            rs.getTimestamp("created_at").toInstant());
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> distinctEntityTypes() {
        return jdbc.queryForList(
            "SELECT DISTINCT entity_type FROM staff_audit ORDER BY entity_type", String.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> distinctActions() {
        return jdbc.queryForList(
            "SELECT DISTINCT action FROM staff_audit ORDER BY action", String.class);
    }

    private Map<String, Object> detail(String raw) {
        if (raw == null) return Map.of();
        try {
            return json.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            // Malformed or unexpectedly-shaped detail must not hide the rest of
            // the trail — the row still names who did what and when.
            return Map.of();
        }
    }
}
