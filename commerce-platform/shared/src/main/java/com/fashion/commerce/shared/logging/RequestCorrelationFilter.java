package com.fashion.commerce.shared.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * One id per request, in the response and in every log line written while
 * handling it — the thing a support ticket or a client-side error report
 * can name, and the thing an operator then greps for across possibly
 * interleaved concurrent requests in the same log stream.
 *
 * <p>Registered ahead of {@code RateLimitFilter} (see {@code
 * RequestCorrelationConfig}), so even a 429 gets an id worth reporting back.
 */
public class RequestCorrelationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    static final String MDC_KEY = "requestId";

    /**
     * Accepted only if it looks like an id and nothing else. An unvalidated
     * caller-supplied value would flow straight into the log stream — a
     * newline in it forges a fake log line, and unbounded length is a small
     * free memory/log-volume amplification. A generated id is always safe to
     * fall back to, so a rejected one costs the caller nothing but its own
     * chosen value.
     */
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{1,100}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String requestId = resolve(request);
        response.setHeader(HEADER, requestId);
        MDC.put(MDC_KEY, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            // MDC is thread-local and the container reuses threads across
            // requests — leaving this set would leak one request's id onto
            // the next request that happens to land on the same thread.
            MDC.remove(MDC_KEY);
        }
    }

    private String resolve(HttpServletRequest request) {
        String supplied = request.getHeader(HEADER);
        if (supplied != null && VALID.matcher(supplied).matches()) {
            return supplied;
        }
        return UUID.randomUUID().toString();
    }
}
