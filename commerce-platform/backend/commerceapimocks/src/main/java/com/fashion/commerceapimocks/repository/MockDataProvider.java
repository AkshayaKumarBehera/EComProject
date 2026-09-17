package com.fashion.commerceapimocks.repository;

/**
 * Supplies one integration's dummy responses.
 *
 * <p>Implementations must be <em>deterministic</em>: the same request produces
 * the same ids and the same body. A mock that returns a fresh random id each
 * call cannot be asserted against, and makes a test that depends on a
 * reference — a capture following an authorize — impossible to write.
 *
 * <p>{@link #deterministicId} is how that is achieved without a counter, which
 * would drift across restarts and between parallel test runs.
 */
public interface MockDataProvider {

    /** The integration key these responses belong to — {@code payment}, {@code logistics}. */
    String integration();

    /**
     * A stable id derived from something the caller sent, so the same request
     * always yields the same id.
     *
     * @param prefix e.g. {@code MOCK-ORDER}
     * @param seed a stable part of the request — an order number, an
     *             idempotency key, a consignment code
     */
    default String deterministicId(String prefix, String seed) {
        int suffix = Math.floorMod(String.valueOf(seed).hashCode(), 90_000) + 10_000;
        return prefix + "-" + suffix;
    }
}
