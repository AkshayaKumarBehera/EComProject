package com.fashion.commerce.crmloyalty.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Future CRM boundary. It owns customer preferences and engagement summaries,
 * not authentication or the customer master record.
 */
public interface CustomerEngagementService {

    Optional<CustomerEngagementProfile> find(UUID customerId);
}
