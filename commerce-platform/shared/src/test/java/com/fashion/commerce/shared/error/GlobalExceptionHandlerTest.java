package com.fashion.commerce.shared.error;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.*;

/**
 * The catch-all for whatever nothing else already answers correctly. The
 * property that matters is the one a Spring-context test cannot see as
 * clearly as a plain unit test can: the original exception's message never
 * reaches the response, because nothing vetted it as safe to expose.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void hides_the_original_message_behind_a_generic_one() {
        RuntimeException withSensitiveDetail = new RuntimeException(
            "duplicate key value violates unique constraint \"customer_email_key\" on /var/data/db");

        ProblemDetail response = handler.onUnexpected(withSensitiveDetail);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(response.getDetail()).doesNotContain("customer_email_key", "/var/data/db");
        assertThat(response.getProperties()).containsEntry("code", "internal_error");
    }

    @Test
    void a_business_exception_still_surfaces_its_own_vetted_message() {
        BusinessException notFound = BusinessException.notFound("Order", "ORD-1");

        ProblemDetail response = handler.onBusiness(notFound);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(response.getDetail()).contains("ORD-1");
    }
}
