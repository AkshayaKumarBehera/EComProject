package com.fashion.commerce.search.api;

/**
 * The search cluster did not answer, or refused a request.
 *
 * <p>Carries the operation and the failure's type only — never a request or
 * response body, which can hold shopper search terms and cluster credentials.
 */
public class SearchClusterUnavailableException extends RuntimeException {

    public SearchClusterUnavailableException(String operation, Throwable cause) {
        super("Search engine " + operation + " failed: "
            + (cause == null ? "unknown" : cause.getClass().getSimpleName()), cause);
    }

    public SearchClusterUnavailableException(String operation, String reason) {
        super("Search engine " + operation + " failed: " + reason);
    }
}
