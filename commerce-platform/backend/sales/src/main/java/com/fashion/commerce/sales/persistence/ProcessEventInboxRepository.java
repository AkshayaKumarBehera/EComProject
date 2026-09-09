package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.ProcessEventInbox;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProcessEventInboxRepository extends JpaRepository<ProcessEventInbox, UUID> {

    Optional<ProcessEventInbox> findByProcessIdAndEventNameAndEventKey(
        UUID processId, String eventName, String eventKey);

    List<ProcessEventInbox> findByProcessIdOrderByReceivedAtAsc(UUID processId);
}
