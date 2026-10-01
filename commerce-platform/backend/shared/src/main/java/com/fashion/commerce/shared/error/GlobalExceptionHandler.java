package com.fashion.commerce.shared.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * RFC 9457 problem+json for every error, matching the published OpenAPI contract.
 * Deliberately not SAP OCC's error-list shape.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail onBusiness(BusinessException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
        pd.setTitle(ex.getCode());
        pd.setProperty("code", ex.getCode());
        ex.getProperties().forEach(pd::setProperty);
        return pd;
    }

    /**
     * Record compact constructors validate their own arguments, so a malformed
     * request body surfaces as IllegalArgumentException. Without this it would be
     * a 500 — telling the caller the server broke when in fact they sent bad input.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail onIllegalArgument(IllegalArgumentException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        pd.setTitle("INVALID_REQUEST");
        pd.setProperty("code", "invalid_request");
        return pd;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail onValidation(MethodArgumentNotValidException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY, "Validation failed");
        pd.setTitle("VALIDATION_FAILED");
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
            .map(fe -> Map.of(
                "field", fe.getField(),
                "code", fe.getCode() == null ? "invalid" : fe.getCode(),
                "message", fe.getDefaultMessage() == null ? "invalid" : fe.getDefaultMessage()))
            .toList();
        pd.setProperty("errors", errors);
        return pd;
    }

    /**
     * A multipart upload over the configured limit is rejected by the servlet
     * container while parsing the body — observed reaching here as a plain
     * {@code IllegalStateException} rather than Spring's own {@code
     * MaxUploadSizeExceededException}, because a filter earlier in the chain
     * touching the request's parameters/parts on a multipart POST forces that
     * parse to happen before Spring's multipart resolver gets to wrap it.
     * Matched by message content — the same heuristic Spring's own {@code
     * StandardMultipartHttpServletRequest} uses internally — since there is
     * no dedicated exception type available at this layer to catch instead.
     */
    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail onIllegalState(IllegalStateException ex) {
        if (indicatesSizeLimit(ex)) {
            log.warn("Upload rejected as too large: {}", ex.getMessage());
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.PAYLOAD_TOO_LARGE, "The uploaded file is too large.");
            pd.setTitle("PAYLOAD_TOO_LARGE");
            pd.setProperty("code", "payload_too_large");
            return pd;
        }
        return onUnexpected(ex);
    }

    private boolean indicatesSizeLimit(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().toLowerCase(Locale.ROOT).contains("size")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Everything genuinely unanticipated — a null reference, a constraint this
     * class never taught to speak BusinessException, a database hiccup. Scoped
     * to {@code RuntimeException} rather than {@code Exception}: Spring's own
     * method-not-allowed, no-handler-found and media-type exceptions are all
     * checked exceptions extending {@code ServletException} or {@code
     * Exception} directly, not this, so they still reach Spring's own
     * resolvers and keep their correct 404/405/415 — this only ever catches
     * what nothing else already answers correctly.
     *
     * <p>The message is never returned to the caller. Unlike {@link
     * BusinessException}, nothing here vetted this exception's message as
     * safe to expose, and a stray SQL fragment or file path in a stack trace
     * is exactly what {@code server.error.include-message: never} exists to
     * stop the servlet container's own default handler from leaking — this
     * handler must not reopen that door.
     */
    @ExceptionHandler(RuntimeException.class)
    public ProblemDetail onUnexpected(RuntimeException ex) {
        log.error("Unhandled exception reaching the API boundary", ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");
        pd.setTitle("INTERNAL_ERROR");
        pd.setProperty("code", "internal_error");
        return pd;
    }
}
