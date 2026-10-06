package com.fashion.commerce.integration.events.aws;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** AWS SNS/SQS transport configuration; credentials use the AWS default chain. */
@ConfigurationProperties(prefix = "commerce.events.aws")
public class AwsEventBridgeProperties {
    private boolean enabled;
    private String region;
    private String endpointOverride;
    private String snsTopicArn;
    private String sqsQueueUrl;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getEndpointOverride() { return endpointOverride; }
    public void setEndpointOverride(String endpointOverride) { this.endpointOverride = endpointOverride; }
    public String getSnsTopicArn() { return snsTopicArn; }
    public void setSnsTopicArn(String snsTopicArn) { this.snsTopicArn = snsTopicArn; }
    public String getSqsQueueUrl() { return sqsQueueUrl; }
    public void setSqsQueueUrl(String sqsQueueUrl) { this.sqsQueueUrl = sqsQueueUrl; }
}
