package com.fashion.commerce.notification.domain;

import com.fashion.commerce.notification.api.NotificationRequest;
import com.fashion.commerce.notification.api.NotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The stand-in provider, used until an SMS gateway and email provider are chosen.
 *
 * <p>It logs rather than pretending to send, and it deliberately never logs the
 * variables: an OTP written to an application log is an OTP in every log
 * aggregator, backup and support screenshot for as long as retention lasts.
 */
@Component
class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    @Override
    public boolean supports(String channel) {
        return true;   // the fallback handles every channel until real providers land
    }

    @Override
    public String send(NotificationRequest request) {
        log.info("[notification] channel={} template={} recipient={} ref={}:{}",
            request.channel(), request.templateCode(), masked(request.recipient()),
            request.referenceType(), request.referenceId());
        return "logged-" + UUID.randomUUID();
    }

    /** Phone numbers and email addresses are personal data; logs are not a safe home for them. */
    private static String masked(String recipient) {
        if (recipient == null || recipient.length() < 4) return "***";
        return "***" + recipient.substring(recipient.length() - 4);
    }
}
