package com.fashion.commerce.payment.persistence;

import com.fashion.commerce.payment.domain.WebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, UUID> {
    Optional<WebhookEvent> findBySourceAndEventKey(String source, String eventKey);
}
