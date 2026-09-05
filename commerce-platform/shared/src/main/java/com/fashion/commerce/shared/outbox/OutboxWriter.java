package com.fashion.commerce.shared.outbox;

import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * The only supported way to emit an event.
 *
 * <p>{@code Propagation.MANDATORY} is the point: publishing outside a
 * transaction is a programming error, because the event would then be durable
 * independently of the change it describes. Failing loudly at the call site is
 * far better than discovering the divergence in production.
 */
@Component
public class OutboxWriter {

    private final OutboxEventRepository events;
    private final ObjectMapper json;

    public OutboxWriter(OutboxEventRepository events, ObjectMapper json) {
        this.events = events;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID publish(String aggregateType, UUID aggregateId, String eventType, Object payload) {
        try {
            return events.save(new OutboxEvent(
                aggregateType, aggregateId, eventType, json.writeValueAsString(payload))).getId();
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException(
                "Event payload for %s is not serialisable".formatted(eventType), e);
        }
    }
}
