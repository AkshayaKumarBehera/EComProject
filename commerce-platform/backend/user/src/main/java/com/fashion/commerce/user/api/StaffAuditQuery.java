package com.fashion.commerce.user.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The read side of {@link StaffAudit} — every write this platform has ever
 * recorded, filterable for the two questions an admin actually asks: "what
 * did this person do" and "who touched this record". {@link StaffAudit}
 * itself stays write-only on purpose (an audit trail that could be queried
 * from the same interface that writes it invites building logic that reacts
 * to it); this is deliberately a separate, read-only seam.
 */
public interface StaffAuditQuery {

    record AuditEntryView(UUID id, UUID staffUserId, String staffEmail, String action,
                          String entityType, String entityId, Map<String, Object> detail,
                          Instant createdAt) {}

    record AuditPage(List<AuditEntryView> items, long totalCount, int page, int size) {}

    /**
     * Every filter is optional; a null value means "any". {@code entityId}
     * without {@code entityType} is refused by the caller's controller layer,
     * not here — entity ids are not unique across entity types.
     */
    AuditPage search(String entityType, String entityId, String action, String staffEmail,
                     Instant from, Instant to, int page, int size);

    /** Populates filter dropdowns from what has actually been recorded, rather than a hardcoded list that goes stale the moment a new action is added. */
    List<String> distinctEntityTypes();

    List<String> distinctActions();
}
