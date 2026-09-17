package com.fashion.commerceapimocks.repository;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Notification-provider bodies.
 *
 * <p>Unlike the others this contract is <em>proposed</em>, not transcribed: no
 * provider is contracted and {@code NotificationSender} has only a logging
 * implementation, so there is no adapter to match. It should be revisited when
 * a provider is chosen — it is the one mock here that could be wrong without
 * anything noticing.
 */
@Component
public class NotificationMockDataProvider implements MockDataProvider {

    @Override
    public String integration() { return "notification"; }

    public Map<String, Object> queued(Map<String, Object> request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messageId", deterministicId("msg_MOCK", String.valueOf(request.get("to"))));
        body.put("channel", request.getOrDefault("channel", "EMAIL"));
        body.put("status", "QUEUED");
        return body;
    }
}
