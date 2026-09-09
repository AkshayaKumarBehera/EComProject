package com.fashion.commerce.notification.api;

import java.util.Map;
import java.util.UUID;

/**
 * One message to send.
 *
 * <p>{@code templateCode} rather than a rendered body: SMS and WhatsApp in India
 * require pre-approved templates registered with the provider, so the platform
 * chooses a template and supplies variables — it cannot compose free text and
 * expect delivery.
 */
public record NotificationRequest(UUID customerId, String recipient, String channel,
                                  String templateCode, Map<String, String> variables,
                                  String referenceType, UUID referenceId) {}
