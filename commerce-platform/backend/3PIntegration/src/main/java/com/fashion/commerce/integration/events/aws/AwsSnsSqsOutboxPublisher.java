package com.fashion.commerce.integration.events.aws;

import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.shared.outbox.OutboxEventPublisher;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.LinkedHashMap;
import java.util.Map;

/** Publishes one versioned envelope to SNS, SQS, or both when configured. */
@Component
@ConditionalOnIntegration(Integration.AWS_EVENTS)
class AwsSnsSqsOutboxPublisher implements OutboxEventPublisher {

    private final SnsClient sns;
    private final SqsClient sqs;
    private final AwsEventBridgeProperties properties;
    private final ObjectMapper json;

    AwsSnsSqsOutboxPublisher(SnsClient sns, SqsClient sqs,
                              AwsEventBridgeProperties properties, ObjectMapper json) {
        this.sns = sns;
        this.sqs = sqs;
        this.properties = properties;
        this.json = json;
    }

    @Override
    public void publish(OutboxEvent event) {
        String body = envelope(event);
        if (hasText(properties.getSnsTopicArn())) {
            sns.publish(PublishRequest.builder().topicArn(properties.getSnsTopicArn()).message(body)
                .messageAttributes(attributes(event)).build());
        }
        if (hasText(properties.getSqsQueueUrl())) {
            sqs.sendMessage(SendMessageRequest.builder().queueUrl(properties.getSqsQueueUrl())
                .messageBody(body).messageAttributes(sqsAttributes(event)).build());
        }
    }

    private String envelope(OutboxEvent event) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("schemaVersion", 1);
        body.put("eventId", event.getId());
        body.put("eventType", event.getEventType());
        body.put("aggregateType", event.getAggregateType());
        body.put("aggregateId", event.getAggregateId());
        body.put("occurredAt", event.getCreatedAt());
        try {
            body.put("payload", json.readTree(event.getPayload()));
            return json.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Outbox payload is not valid JSON: " + event.getId(), e);
        }
    }

    private static Map<String, MessageAttributeValue> attributes(OutboxEvent event) {
        return Map.of("eventType", text(event.getEventType()),
            "aggregateType", text(event.getAggregateType()));
    }

    private static MessageAttributeValue text(String value) {
        return MessageAttributeValue.builder().dataType("String").stringValue(value).build();
    }

    private static Map<String, software.amazon.awssdk.services.sqs.model.MessageAttributeValue>
            sqsAttributes(OutboxEvent event) {
        return Map.of("eventType", sqsText(event.getEventType()),
            "aggregateType", sqsText(event.getAggregateType()));
    }

    private static software.amazon.awssdk.services.sqs.model.MessageAttributeValue sqsText(String value) {
        return software.amazon.awssdk.services.sqs.model.MessageAttributeValue.builder()
            .dataType("String").stringValue(value).build();
    }

    private static boolean hasText(String value) { return value != null && !value.isBlank(); }
}
