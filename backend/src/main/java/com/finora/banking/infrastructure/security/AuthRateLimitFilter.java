package com.finora.banking.infrastructure.security;

import com.finora.banking.adapter.in.web.exception.ApiErrorCode;
import com.finora.banking.adapter.in.web.exception.ErrorResponses;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

/** Local, bounded limiter. Forwarded identity requires a separately authenticated proxy. */
public final class AuthRateLimitFilter extends OncePerRequestFilter {

    public static final String PROXY_KEY_HEADER = "X-Finora-Proxy-Key";
    public static final String CLIENT_IP_HEADER = "X-Finora-Client-IP";

    private static final int MAXIMUM_CLIENTS = 10_000;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final Map<String, Window> clients = new HashMap<>();
    private final ErrorResponses errors;
    private final Clock clock;
    private final int limit;
    private final byte[] proxyKey;

    public AuthRateLimitFilter(ErrorResponses errors, Clock clock, int limit) {
        this(errors, clock, limit, "");
    }

    public AuthRateLimitFilter(ErrorResponses errors, Clock clock, int limit, String proxySecret) {
        if (limit < 1) {
            throw new IllegalArgumentException("Rate limit must be positive");
        }
        this.errors = errors;
        this.clock = clock;
        this.limit = limit;
        if (!proxySecret.isEmpty() && !proxySecret.matches("[A-Za-z0-9+/=_-]{32,128}")) {
            throw new IllegalArgumentException("PROXY_SHARED_SECRET must be empty or a separate random key of 32..128 safe characters");
        }
        this.proxyKey = proxySecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        return !"POST".equals(request.getMethod()) || !("/api/auth/login".equals(path)
                || "/api/auth/register".equals(path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long wait = acquire(clientAddress(request) + ":" + UrlPathHelper.defaultInstance.getPathWithinApplication(request));
        if (wait > 0) {
            response.setHeader("Retry-After", Long.toString(wait));
            errors.write(ApiErrorCode.AUTH_RATE_LIMITED, request, response);
            return;
        }
        chain.doFilter(request, response);
    }

    private String clientAddress(HttpServletRequest request) {
        String suppliedKey = request.getHeader(PROXY_KEY_HEADER);
        String client = request.getHeader(CLIENT_IP_HEADER);
        if (proxyKey.length > 0 && suppliedKey != null && suppliedKey.length() <= 128
                && MessageDigest.isEqual(proxyKey, suppliedKey.getBytes(StandardCharsets.UTF_8))
                && client != null && client.matches("[0-9a-fA-F:.]{1,45}")) {
            return client.toLowerCase(java.util.Locale.ROOT);
        }
        // Direct requests and forged/missing proxy credentials retain the strict peer quota.
        return request.getRemoteAddr();
    }

    private synchronized long acquire(String client) {
        Instant now = clock.instant();
        Window current = clients.get(client);
        if (current == null || !now.isBefore(current.expiresAt())) {
            if (clients.size() >= MAXIMUM_CLIENTS) {
                clients.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().expiresAt()));
                if (!clients.containsKey(client) && clients.size() >= MAXIMUM_CLIENTS) {
                    return WINDOW.toSeconds();
                }
            }
            clients.put(client, new Window(now.plus(WINDOW), 1));
            return 0;
        }
        if (current.attempts() >= limit) {
            return Math.max(1, Duration.between(now, current.expiresAt()).toSeconds() + 1);
        }
        clients.put(client, new Window(current.expiresAt(), current.attempts() + 1));
        return 0;
    }

    private record Window(Instant expiresAt, int attempts) {}
}
