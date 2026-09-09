package com.fashion.commerce.shared.config;

import java.util.Optional;

/**
 * A generic, key-by-name lookup over whatever this deployment's environment
 * actually resolves — SAP Commerce's {@code ConfigurationService.getString(key)}
 * equivalent. Every other configuration seam in this codebase (
 * {@code UserProperties}, {@code MediaProperties}, {@code RateLimitProperties})
 * is a dedicated, strongly-typed record for one feature's own known settings,
 * and stays that way — those are still the right shape for anything a
 * developer writes code against. This exists for the other case: a value
 * named by a plain string key, possibly one that does not exist yet when this
 * class is compiled, read by a caller that only knows the key at runtime.
 *
 * <p>Backed by Spring's own {@code Environment}, so the precedence a value
 * resolves through is the one Spring already documents and this codebase
 * already relies on elsewhere: an OS environment variable or system property
 * outranks {@code application-<profile>.yml}, which outranks the base {@code
 * application.yml}. Nothing here duplicates that layering — it only exposes
 * it under one generic name-value seam.
 */
public interface DynamicConfigService {

    Optional<String> get(String key);

    String get(String key, String fallback);

    int getInt(String key, int fallback);

    boolean getBoolean(String key, boolean fallback);
}
