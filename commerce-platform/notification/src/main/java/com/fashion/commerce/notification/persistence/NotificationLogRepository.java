package com.fashion.commerce.notification.persistence;

import com.fashion.commerce.notification.domain.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    List<NotificationLog> findByRecipientOrderByCreatedAtDesc(String recipient);

    List<NotificationLog> findByReferenceTypeAndReferenceId(String referenceType, UUID referenceId);
}
