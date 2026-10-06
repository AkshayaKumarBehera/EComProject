package com.fashion.commerce.integration.endpoint;

import java.net.URI;

/**
 * Answers "where do I send this integration's calls" — and nothing else.
 *
 * <p>An adapter asks for a base URL by logical name and never learns whether it
 * got a provider or a mock. That is the entire switching mechanism: business
 * code contains no mode check, and no integration has a second implementation
 * class selected at wiring time.
 */
public interface ExternalApiEndpointResolver {

    /**
     * @param integration a logical name — {@code razorpay}, {@code stripe},
     *                    {@code logistics}, {@code vendor}, {@code notification}
     * @throws IllegalStateException if the resolved mode has no base URL
     *         configured, which is a deployment mistake worth failing on rather
     *         than sending a request to {@code null/orders}
     */
    URI resolve(String integration);

    /** The base URL as a string, for a client that concatenates paths. */
    default String resolveBaseUrl(String integration) { return resolve(integration).toString(); }

    /** Whether this integration is currently pointed at the mock server. */
    boolean isMocked(String integration);
}
