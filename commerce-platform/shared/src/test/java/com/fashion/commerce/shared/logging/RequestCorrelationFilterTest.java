package com.fashion.commerce.shared.logging;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestCorrelationFilterTest {

    private final RequestCorrelationFilter filter = new RequestCorrelationFilter();

    @Test
    void generates_an_id_and_echoes_it_in_the_response_header() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        String id = response.getHeader(RequestCorrelationFilter.HEADER);
        assertThat(id).isNotBlank();
    }

    @Test
    void a_well_formed_caller_supplied_id_is_kept() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestCorrelationFilter.HEADER, "checkout-web-a1b2c3");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(RequestCorrelationFilter.HEADER)).isEqualTo("checkout-web-a1b2c3");
    }

    @Test
    void a_malicious_caller_supplied_value_is_replaced_rather_than_logged_verbatim() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestCorrelationFilter.HEADER, "id\nX-Forged-Header: yes");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        String id = response.getHeader(RequestCorrelationFilter.HEADER);
        assertThat(id).doesNotContain("\n", "Forged");
    }

    @Test
    void the_id_is_on_the_mdc_during_the_request_and_gone_after() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenDuringRequest = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seenDuringRequest.set(MDC.get("requestId")));

        assertThat(seenDuringRequest.get())
            .as("every log line written while handling the request should carry the id")
            .isEqualTo(response.getHeader(RequestCorrelationFilter.HEADER));
        assertThat(MDC.get("requestId"))
            .as("must not leak onto whatever request the container's thread handles next")
            .isNull();
    }
}
