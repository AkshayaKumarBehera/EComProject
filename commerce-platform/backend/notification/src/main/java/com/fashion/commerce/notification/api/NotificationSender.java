package com.fashion.commerce.notification.api;

/**
 * The provider port.
 *
 * <p>An interface with one implementation today, unlike most services here,
 * because the second implementation is certain rather than speculative: an SMS
 * gateway and an email provider are contracted separately, and neither is chosen
 * yet. The seam is the point.
 */
public interface NotificationSender {

    /** Channels this sender handles: EMAIL, SMS, WHATSAPP, PUSH. */
    boolean supports(String channel);

    /**
     * @return the provider's message id, for reconciling delivery receipts
     * @throws RuntimeException on a transient failure — the outbox will retry
     */
    String send(NotificationRequest request);
}
