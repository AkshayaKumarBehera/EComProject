package com.fashion.commerceapimocks.repository;

import com.fashion.commerceapimocks.fixture.MockFixtureLoader;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Notification-provider bodies, from {@code mock-data/notification/}.
 *
 * <p>Unlike the others this contract is <em>proposed</em>, not transcribed: no
 * provider is contracted and {@code NotificationSender} has only a logging
 * implementation, so there is no adapter to match. It should be revisited when
 * a provider is chosen — it is the one fixture here that could be wrong without
 * anything noticing.
 */
@Component
public class NotificationMockDataProvider implements MockDataProvider {

    private static final String FIXTURE_ACCEPTED_AT = "2025-01-01T00:00:00Z";

    private final MockFixtureLoader fixtures;

    NotificationMockDataProvider(MockFixtureLoader fixtures) { this.fixtures = fixtures; }

    @Override
    public String integration() { return "notification"; }

    public Map<String, Object> queued(Map<String, Object> request) {
        return fixtures.load(integration(), "message-queued", Map.of(
            "messageId", deterministicId("msg_MOCK", String.valueOf(request.get("to"))),
            "channel", request.getOrDefault("channel", "EMAIL"),
            "acceptedAt", FIXTURE_ACCEPTED_AT));
    }
}
