package com.finora.banking.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import jakarta.servlet.ServletException;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    @Test
    void propagatesAValidIdAndCleansTheRequestContext() throws Exception {
        String id = UUID.randomUUID().toString();
        var request = new MockHttpServletRequest("GET", "/api/users/me");
        request.addHeader(CorrelationIdFilter.HEADER, id);
        var response = new MockHttpServletResponse();
        new CorrelationIdFilter().doFilter(request, response, (incoming, outgoing) ->
                assertThat(MDC.get("correlationId")).isEqualTo(id));
        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(id);
        assertThat(MDC.get("correlationId")).isNull();
    }

    @Test
    void replacesUntrustedValuesAndRestoresThePreviousContextEvenOnFailure() throws Exception {
        MDC.put("correlationId", "previous-context");
        try {
            var request = new MockHttpServletRequest("GET", "/api/users/me");
            request.addHeader(CorrelationIdFilter.HEADER, "not-a-valid-diagnostic-id");
            var response = new MockHttpServletResponse();
            assertThatThrownBy(() -> new CorrelationIdFilter().doFilter(request, response, (incoming, outgoing) -> {
                assertThat(MDC.get("correlationId")).isNotEqualTo("not-a-valid-diagnostic-id");
                assertThat(UUID.fromString(MDC.get("correlationId"))).isNotNull();
                throw new ServletException("Simulated request failure");
            })).isInstanceOf(ServletException.class);
            assertThat(MDC.get("correlationId")).isEqualTo("previous-context");
        } finally {
            MDC.remove("correlationId");
        }
    }
}
