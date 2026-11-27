package com.finora.banking.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finora.banking.adapter.in.web.exception.ErrorResponses;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

class AuthRateLimitFilterTest {

    private final MutableClock clock = new MutableClock();
    private AuthRateLimitFilter filter;
    private ErrorResponses errors;
    private static final String PROXY_SECRET = "test-only-independent-proxy-key-32-characters";

    @BeforeEach
    void setUp() {
        var messages = new StaticMessageSource();
        messages.addMessage("error.rate_limited", Locale.ENGLISH, "Too many attempts.");
        var locale = new AcceptHeaderLocaleResolver();
        locale.setDefaultLocale(Locale.ENGLISH);
        errors = new ErrorResponses(messages, locale, new ObjectMapper());
        filter = new AuthRateLimitFilter(errors, clock, 10);
    }

    @Test
    void limitsTheEleventhRequestAndDoesNotTrustForwardedHeaders() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) {
            assertThat(request("/api/auth/login", "127.0.0.1", "1.2.3." + attempt).getStatus()).isEqualTo(204);
        }
        var blocked = request("/api/auth/login", "127.0.0.1", "9.9.9.9");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(Long.parseLong(blocked.getHeader("Retry-After"))).isBetween(1L, 901L);
        assertThat(blocked.getContentAsString()).contains("AUTH_RATE_LIMITED", "Too many attempts.");
    }

    @Test
    void isolatesRoutesAndAddressesAndReopensAnExpiredWindow() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) {
            request("/api/auth/login", "127.0.0.1", "");
        }
        assertThat(request("/api/auth/login", "127.0.0.2", "").getStatus()).isEqualTo(204);
        assertThat(request("/api/auth/register", "127.0.0.1", "").getStatus()).isEqualTo(204);
        assertThat(request("/actuator/health/readiness", "127.0.0.1", "").getStatus()).isEqualTo(204);
        clock.now = clock.now.plusSeconds(900);
        assertThat(request("/api/auth/login", "127.0.0.1", "").getStatus()).isEqualTo(204);
    }

    @Test
    void boundsMemoryAndFailsClosedWhenTheClientCapacityIsExhausted() throws Exception {
        for (int client = 0; client < 10_000; client++) {
            assertThat(request("/api/auth/login", "client-" + client, "").getStatus()).isEqualTo(204);
        }
        assertThat(request("/api/auth/login", "additional-client", "").getStatus()).isEqualTo(429);
        clock.now = clock.now.plusSeconds(900);
        assertThat(request("/api/auth/login", "additional-client", "").getStatus()).isEqualTo(204);
    }

    @Test
    void cannotBypassTheLimitByEncodingTheRoute() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) {
            request("/api/auth/login", "127.0.0.1", "");
        }
        assertThat(request("/api/auth/%6cogin", "127.0.0.1", "").getStatus()).isEqualTo(429);
    }

    @Test
    void authenticatesTheProxyBeforeIsolatingClientAddresses() throws Exception {
        filter = new AuthRateLimitFilter(errors, clock, 10, PROXY_SECRET);
        for (int attempt = 0; attempt < 10; attempt++) {
            assertThat(proxyRequest(PROXY_SECRET, "192.0.2.1").getStatus()).isEqualTo(204);
        }
        assertThat(proxyRequest(PROXY_SECRET, "192.0.2.1").getStatus()).isEqualTo(429);
        assertThat(proxyRequest(PROXY_SECRET, "192.0.2.2").getStatus()).isEqualTo(204);
    }

    @Test
    void forgedProxyCredentialsCannotRotateTheClientQuota() throws Exception {
        filter = new AuthRateLimitFilter(errors, clock, 10, PROXY_SECRET);
        for (int attempt = 0; attempt < 10; attempt++) {
            assertThat(proxyRequest("forged-key", "192.0.2." + attempt).getStatus()).isEqualTo(204);
        }
        assertThat(proxyRequest("forged-key", "198.51.100.1").getStatus()).isEqualTo(429);
    }

    @Test
    void proxyHeadersAreIgnoredWhenProxyTrustIsNotConfigured() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) proxyRequest(PROXY_SECRET, "192.0.2." + attempt);
        assertThat(proxyRequest(PROXY_SECRET, "198.51.100.1").getStatus()).isEqualTo(429);
    }

    @Test
    void rejectsMalformedProxyConfigurationAndFallsBackForInvalidClientHeaders() throws Exception {
        assertThatThrownBy(() -> new AuthRateLimitFilter(errors, clock, 10, "short")).isInstanceOf(IllegalArgumentException.class);
        filter = new AuthRateLimitFilter(errors, clock, 10, PROXY_SECRET);
        for (int attempt = 0; attempt < 10; attempt++) proxyRequest(PROXY_SECRET, "not-an-ip-" + attempt);
        assertThat(proxyRequest(PROXY_SECRET, "not-an-ip").getStatus()).isEqualTo(429);
    }

    private MockHttpServletResponse proxyRequest(String key, String client) throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("172.20.0.10");
        request.addHeader(AuthRateLimitFilter.PROXY_KEY_HEADER, key);
        request.addHeader(AuthRateLimitFilter.CLIENT_IP_HEADER, client);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (incoming, outgoing) -> ((HttpServletResponse) outgoing).setStatus(204));
        return response;
    }

    private MockHttpServletResponse request(String path, String address, String forwarded) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(address);
        request.addHeader("X-Forwarded-For", forwarded);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (incoming, outgoing) -> ((HttpServletResponse) outgoing).setStatus(204));
        return response;
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-11-27T12:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
