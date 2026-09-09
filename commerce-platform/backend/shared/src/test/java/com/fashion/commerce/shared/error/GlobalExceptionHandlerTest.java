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

    @Test
    void an_oversized_upload_gets_413_not_a_generic_500() {
        // The real shape observed from a live upload: the servlet container's
        // own IllegalStateException, wrapping the size-limit exception as its
        // cause, rather than Spring's MaxUploadSizeExceededException.
        IllegalStateException containerLevel = new IllegalStateException(
            "org.apache.tomcat.util.http.fileupload.impl.SizeLimitExceededException: "
            + "the request was rejected because its size (30733184) exceeds the configured maximum (10485760)");

        ProblemDetail response = handler.onIllegalState(containerLevel);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE.value());
        assertThat(response.getProperties()).containsEntry("code", "payload_too_large");
    }

    @Test
    void an_unrelated_illegal_state_still_falls_back_to_the_generic_handler() {
        ProblemDetail response = handler.onIllegalState(new IllegalStateException("bean not initialised"));

        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(response.getProperties()).containsEntry("code", "internal_error");
    }
}
