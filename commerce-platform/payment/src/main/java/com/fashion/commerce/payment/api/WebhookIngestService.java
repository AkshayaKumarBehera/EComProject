package com.fashion.commerce.payment.api;

public interface WebhookIngestService {

    /**
     * Verifies, lands and processes a Razorpay callback.
     *
     * @param rawBody  the body exactly as received — re-serialising it breaks the signature
     * @param signature the {@code X-Razorpay-Signature} header
     * @param eventId   the {@code X-Razorpay-Event-Id} header — Razorpay's own
     *                  delivery id, repeated on every retry, and therefore the
     *                  most reliable deduplication key. May be absent.
     * @return what happened, for the response body and for tests
     * @throws com.fashion.commerce.shared.error.BusinessException 401 if the signature is invalid
     */
    Result ingest(String rawBody, String signature, String eventId);

    enum Result { PROCESSED, DUPLICATE, IGNORED }
}
