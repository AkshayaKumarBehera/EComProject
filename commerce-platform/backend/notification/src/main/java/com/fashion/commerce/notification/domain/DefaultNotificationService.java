package com.fashion.commerce.notification.domain;

import com.fashion.commerce.notification.api.NotificationRequest;
import com.fashion.commerce.notification.api.NotificationSender;
import com.fashion.commerce.notification.api.NotificationService;
import com.fashion.commerce.notification.persistence.NotificationLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class DefaultNotificationService implements NotificationService {

    private final List<NotificationSender> senders;
    private final NotificationLogRepository logs;

    DefaultNotificationService(List<NotificationSender> senders, NotificationLogRepository logs) {
        this.senders = senders;
        this.logs = logs;
    }

    @Override
    @Transactional
    public void send(NotificationRequest request) {
        NotificationLog record = logs.save(new NotificationLog(request.customerId(),
            request.recipient(), request.channel(), request.templateCode(),
            request.referenceType(), request.referenceId()));

        NotificationSender sender = senders.stream()
            .filter(s -> s.supports(request.channel()))
            .findFirst()
            .orElse(null);

        if (sender == null) {
            // Recorded, not thrown: no provider for a channel is a configuration
            // gap, and retrying it every two seconds forever helps nobody.
            record.markSuppressed("No sender configured for channel " + request.channel());
            return;
        }

        try {
            record.markSent(sender.send(request));
        } catch (RuntimeException e) {
            record.markFailed(e.toString());
            // Rethrown so the outbox retries with backoff. The log row above is
            // written in this same transaction and would roll back with it, which
            // is correct: the attempt did not happen from the provider's side.
            throw e;
        }
    }
}
