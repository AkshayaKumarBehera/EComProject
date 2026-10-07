package com.fashion.commerce.integration.resilience;

/**
 * Identifies one outbound call to somebody else's server, for the resilience
 * layer to key its circuit breaker, retry and bulkhead on.
 *
 * @param integration the family this call belongs to — {@code payment},
 *        {@code logistics}, {@code vendor}, {@code notification}. Names the
 *        Resilience4j <em>config</em> block, so policy is set per family.
 * @param instanceKey which remote system inside that family. One breaker per
 *        remote system, never one per family: Stripe failing must not open
 *        Razorpay's breaker, and — the case that is easy to miss — one failing
 *        3PL must not stop parcels going to a healthy one, because fulfilment
 *        endpoints come from {@code fulfilment_partner} rows and several
 *        partners run at once.
 * @param operation what is being attempted ({@code authorize}, {@code capture},
 *        {@code dispatch}). Logged and tagged on metrics; never part of the
 *        breaker key, since a provider is up or down as a whole.
 * @param idempotent whether repeating this call is safe. Drives retry: a
 *        timeout on a non-idempotent capture may mean the provider captured,
 *        and retrying it risks charging a customer twice. See
 *        {@link ExternalApiResilienceProperties}.
 */
public record OutboundCall(String integration, String instanceKey, String operation,
                           boolean idempotent) {

    public OutboundCall {
        if (integration == null || integration.isBlank()) {
            throw new IllegalArgumentException("integration is required");
        }
        if (instanceKey == null || instanceKey.isBlank()) {
            throw new IllegalArgumentException("instanceKey is required");
        }
    }

    /** {@code payment-razorpay}, {@code logistics-ACME-3PL} — the breaker/bulkhead instance name. */
    public String instanceName() {
        return integration + "-" + instanceKey;
    }

    /** A call that is safe to repeat — the provider dedupes it, or it has no effect twice. */
    public static OutboundCall idempotent(String integration, String instanceKey, String operation) {
        return new OutboundCall(integration, instanceKey, operation, true);
    }

    /** A call that must never be repeated automatically — see {@code idempotent}. */
    public static OutboundCall nonIdempotent(String integration, String instanceKey, String operation) {
        return new OutboundCall(integration, instanceKey, operation, false);
    }
}
