package com.fashion.commerce.content.api;

/**
 * The CMS could not be reached, or refused.
 *
 * <p>A distinct type, rather than an empty page, because the whole value of this
 * boundary is that an outage is visible. A storefront may well choose to render
 * without the hero rather than show an error — that is a presentation decision —
 * but it has to be able to tell that it is degrading, and an operator has to be
 * able to tell that content is missing because a system is down rather than
 * because nobody wrote any.
 *
 * <p>Deliberately not a {@code BusinessException}: nothing the customer did
 * caused it, and mapping it onto a 4xx would blame the request for someone
 * else's server being down.
 */
public class ContentUnavailableException extends RuntimeException {

    private final String slug;

    public ContentUnavailableException(String slug, String message, Throwable cause) {
        super(message, cause);
        this.slug = slug;
    }

    public String slug() { return slug; }
}
