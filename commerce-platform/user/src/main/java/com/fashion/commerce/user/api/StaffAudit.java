package com.fashion.commerce.user.api;

import java.util.Map;
import java.util.UUID;

/**
 * Records who did what.
 *
 * <p>{@code price_row} records the price, not the hand that set it, and "who
 * changed this to 499" is asked weeks later when a customer disputes a charge.
 * The trail is append-only and keeps the operator's email as a copy, so it still
 * names someone after the account is deleted.
 */
public interface StaffAudit {

    void record(String action, String entityType, String entityId, Map<String, ?> detail);

    /** Attributed to a specific operator rather than the caller — for background jobs. */
    void recordAs(UUID staffUserId, String email, String action, String entityType,
                  String entityId, Map<String, ?> detail);
}
