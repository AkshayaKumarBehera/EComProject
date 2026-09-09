package com.fashion.commerce.occ.web;

import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Errors as the OCC contract declares them: a status and no body.
 *
 * <p>Scoped to this package so the storefront keeps its RFC 9457 problem
 * documents. The two surfaces answer to different contracts, and flattening the
 * native one to bare statuses to satisfy a compatibility layer would be the tail
 * wagging the dog.
 *
 * <p>The token endpoint is the exception: RFC 6749 requires a JSON body naming
 * the error, and an OCC client reads {@code error} to tell a bad secret from a
 * bad password. So it keeps one.
 */
@RestControllerAdvice(basePackages = "com.fashion.commerce.occ")
class OccErrorHandler {

    record OAuthError(String error, String error_description) {}

    /**
     * A malformed request body is a 400 here, not the platform's 422.
     *
     * <p>The two surfaces answer to different conventions: this one already
     * returns bare statuses rather than problem documents, and an OOTB client
     * branches on 400 for a bad body. Mapping it in this advice rather than
     * changing the shared handler keeps the storefront's 422 convention intact.
     */
    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    ResponseEntity<Void> handleValidation() {
        return ResponseEntity.badRequest().build();
    }

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<?> handle(BusinessException e, jakarta.servlet.http.HttpServletRequest request) {
        if (request.getRequestURI().startsWith("/authorizationserver")) {
            return ResponseEntity.status(e.getStatus())
                // no-store on the failure too: the request that produced it
                // carried the credentials, and a cached 401 keyed on that URL
                // would leak which secrets have been tried.
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .header(org.springframework.http.HttpHeaders.PRAGMA, "no-cache")
                .body(new OAuthError(e.getCode(), e.getMessage()));
        }
        // 404 and the rest carry no content, which is what the contract says and
        // what a client that only reads the status code expects.
        return ResponseEntity.status(e.getStatus()).build();
    }
}
