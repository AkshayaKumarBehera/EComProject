package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Component
class DefaultStaffAudit implements StaffAudit {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    DefaultStaffAudit(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * Joins the caller's transaction deliberately.
     *
     * <p>An audit row for a price change that was then rolled back is worse than
     * no row: it says something happened that did not, and the next person to
     * read the trail has no way to tell. The trail describes committed facts.
     */
    /** Attribution for work with no signed-in operator behind it. */
    private static final String SYSTEM = "system";

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String entityType, String entityId, Map<String, ?> detail) {
        // Falls back to a system actor rather than recording nothing. Some real
        // writes have no principal — the bootstrap administrator, a migration, a
        // scheduled job — and skipping those leaves the most sensitive account in
        // the system with no creation record at all. "Created by system" is a
        // worse answer than a name and a far better one than silence.
        CurrentStaff.find().ifPresentOrElse(
            staff -> recordAs(staff.id(), staff.email(), action, entityType, entityId, detail),
            () -> recordAs(null, SYSTEM, action, entityType, entityId, detail));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAs(UUID staffUserId, String email, String action, String entityType,
                         String entityId, Map<String, ?> detail) {
        try {
            jdbc.update("""
                INSERT INTO staff_audit (staff_user_id, staff_email, action,
                                         entity_type, entity_id, detail)
                VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb))
                """, staffUserId, email, action, entityType, entityId,
                json.writeValueAsString(detail == null ? Map.of() : detail));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Audit detail is not serialisable", e);
        }
    }
}
