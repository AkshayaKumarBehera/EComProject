package com.fashion.commerce.integration.events.aws;

import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sqs.SqsClient;

import java.net.URI;

@Configuration
@EnableConfigurationProperties(AwsEventBridgeProperties.class)
@ConditionalOnIntegration(Integration.AWS_EVENTS)
class AwsEventBridgeConfiguration {

    @Bean
    SnsClient snsClient(AwsEventBridgeProperties properties) {
        validate(properties);
        var builder = SnsClient.builder().region(Region.of(properties.getRegion()));
        if (hasText(properties.getEndpointOverride())) builder.endpointOverride(URI.create(properties.getEndpointOverride()));
        return builder.build();
    }

    @Bean
    SqsClient sqsClient(AwsEventBridgeProperties properties) {
        validate(properties);
        var builder = SqsClient.builder().region(Region.of(properties.getRegion()));
        if (hasText(properties.getEndpointOverride())) builder.endpointOverride(URI.create(properties.getEndpointOverride()));
        return builder.build();
    }

    private static boolean hasText(String value) { return value != null && !value.isBlank(); }

    private static void validate(AwsEventBridgeProperties properties) {
        if (!hasText(properties.getSnsTopicArn()) && !hasText(properties.getSqsQueueUrl())) {
            throw new IllegalStateException("AWS event publishing is enabled but neither SNS topic ARN nor SQS queue URL is configured");
        }
    }
}
