# AWS SNS/SQS outbox integration

The application remains transactional-outbox first. Domain changes and their
`outbox_event` row commit together; the scheduled dispatcher then publishes a
versioned JSON envelope to AWS. If AWS is unavailable, the row is retained and
retried with the existing exponential backoff.

Enable the transport only in an AWS environment:

```yaml
commerce.events.aws.enabled: true
commerce.events.aws.region: ap-south-1
commerce.events.aws.sns-topic-arn: arn:aws:sns:ap-south-1:123456789012:commerce-events
commerce.events.aws.sqs-queue-url: https://sqs.ap-south-1.amazonaws.com/123456789012/commerce-events
```

Use workload IAM roles / the AWS default credential provider chain; do not put
access keys in application configuration. `AWS_EVENTS_ENDPOINT_OVERRIDE` can
point to LocalStack for local integration testing.

Every message has `schemaVersion`, `eventId`, `eventType`, `aggregateType`,
`aggregateId`, `occurredAt`, and the original JSON `payload`. Delivery is
at-least-once. Consumers must deduplicate by `eventId` and be idempotent.

Usually choose **SNS** and subscribe SQS queues for fan-out. Configure a direct
SQS URL only for a single-consumer path. Do not configure a direct queue that is
also subscribed to the configured SNS topic unless duplicate deliveries are
explicitly desired and handled.
