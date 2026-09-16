package com.fashion.commerce.sales.api;

/**
 * What the fulfilment source said.
 *
 * <p>{@code ACCEPTED_PENDING} is a distinct outcome rather than a flavour of
 * accepted, and drop-shipping is why: a vendor acknowledges the order
 * immediately but allocates and labels it on its own schedule, so the
 * tracking number arrives later by callback. Collapsing that into
 * {@code ACCEPTED} would mark a parcel shipped with no way to track it;
 * collapsing it into {@code REJECTED} would cancel orders a vendor is about
 * to ship. The same distinction {@code GatewayResult.REVIEW} draws for a
 * payment confirmed out-of-band.
 */
public record DispatchResult(Outcome outcome, String partnerReference,
                             String carrier, String trackingId,
                             String errorCode, String errorMessage) {

    public enum Outcome {
        /** Moving, and identified — safe to mark the parcel shipped. */
        ACCEPTED,
        /** Taken, but not yet labelled; tracking follows by callback. */
        ACCEPTED_PENDING,
        /** The source refused it — out of stock, outside service area, bad address. */
        REJECTED,
        /** The call itself failed. Retryable; the parcel has not moved. */
        ERROR
    }

    public boolean isAccepted() {
        return outcome == Outcome.ACCEPTED || outcome == Outcome.ACCEPTED_PENDING;
    }

    public static DispatchResult accepted(String partnerReference, String carrier, String trackingId) {
        return new DispatchResult(Outcome.ACCEPTED, partnerReference, carrier, trackingId, null, null);
    }

    public static DispatchResult acceptedPending(String partnerReference) {
        return new DispatchResult(Outcome.ACCEPTED_PENDING, partnerReference, null, null, null, null);
    }

    public static DispatchResult rejected(String code, String message) {
        return new DispatchResult(Outcome.REJECTED, null, null, null, code, message);
    }

    public static DispatchResult error(String code, String message) {
        return new DispatchResult(Outcome.ERROR, null, null, null, code, message);
    }
}
