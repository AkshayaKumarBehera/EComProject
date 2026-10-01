package com.fashion.commerce.shared.error;

import org.springframework.http.HttpStatus;
import java.util.Map;

/** Carries a machine-readable code so clients branch on `code`, not on message text. */
public class BusinessException extends RuntimeException {

    private final String code;
    private final HttpStatus status;
    private final Map<String, Object> properties;

    public BusinessException(String code, HttpStatus status, String message) {
        this(code, status, message, Map.of());
    }

    public BusinessException(String code, HttpStatus status, String message,
                             Map<String, Object> properties) {
        super(message);
        this.code = code;
        this.status = status;
        this.properties = properties == null ? Map.of() : Map.copyOf(properties);
    }

    public static BusinessException notFound(String what, Object id) {
        return new BusinessException("NOT_FOUND", HttpStatus.NOT_FOUND,
            "%s not found: %s".formatted(what, id));
    }

    public static BusinessException conflict(String code, String message) {
        return new BusinessException(code, HttpStatus.CONFLICT, message);
    }

    public static BusinessException conflict(String code, String message,
                                             Map<String, Object> properties) {
        return new BusinessException(code, HttpStatus.CONFLICT, message, properties);
    }

    /** The server cannot serve this yet — a misconfiguration, not the caller's fault. */
    public static BusinessException unavailable(String code, String message) {
        return new BusinessException(code, HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    public static BusinessException badRequest(String code, String message) {
        return new BusinessException(code, HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Authentication failed. The message is deliberately vague at every call
     * site: distinguishing "no such account" from "wrong credential" turns the
     * login endpoint into an account-existence oracle.
     */
    public static BusinessException unauthorized(String code, String message) {
        return new BusinessException(code, HttpStatus.UNAUTHORIZED, message);
    }

    /** The caller is authenticated but not allowed to touch this resource. */
    public static BusinessException forbidden(String code, String message) {
        return new BusinessException(code, HttpStatus.FORBIDDEN, message);
    }

    public static BusinessException tooManyRequests(String code, String message) {
        return new BusinessException(code, HttpStatus.TOO_MANY_REQUESTS, message);
    }

    public static BusinessException unprocessable(String code, String message) {
        return new BusinessException(code, HttpStatus.UNPROCESSABLE_ENTITY, message);
    }

    public String getCode() { return code; }
    public HttpStatus getStatus() { return status; }
    public Map<String, Object> getProperties() { return properties; }
}
