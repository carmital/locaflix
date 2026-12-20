package com.locaflix.server.security;

import com.locaflix.server.config.LocaflixSecurityProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@RequiredArgsConstructor
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> RATE_LIMITED_PATHS = Set.of(
            "/api/v1/auth/login",
            "/api/v1/auth/device-code");

    private final LocaflixSecurityProperties securityProperties;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, Deque<Instant>> attemptsByIp = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain) throws ServletException, IOException {
        if (!isRateLimitedRequest(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        final String clientIp = resolveClientIp(request);
        if (!tryAcquire(request.getRequestURI(), clientIp)) {
            final long retryAfterSeconds = securityProperties.loginRateLimitWindowSeconds();
            log.warn("Rate limit exceeded on path={} ip={}", request.getRequestURI(), clientIp);
            writeTooManyRequestsResponse(request, response, retryAfterSeconds);
            return;
        }

        filterChain.doFilter(request, response);
    }

    public boolean tryAcquire(final String clientIp) {
        return tryAcquire("/api/v1/auth/login", clientIp);
    }

    public boolean tryAcquire(final String endpointPath, final String clientIp) {
        final Instant now = Instant.now(clock);
        final Instant windowStart = now.minusSeconds(securityProperties.loginRateLimitWindowSeconds());
        final int maxAttempts = securityProperties.loginRateLimitMaxAttempts();

        final String bucketKey = endpointPath + "|" + clientIp;
        final Deque<Instant> timestamps = attemptsByIp.computeIfAbsent(bucketKey, _ -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(windowStart)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxAttempts) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    public void reset() {
        attemptsByIp.clear();
    }

    private static boolean isRateLimitedRequest(final HttpServletRequest request) {
        return HttpMethod.POST.matches(request.getMethod())
                && RATE_LIMITED_PATHS.contains(request.getRequestURI());
    }

    private static String resolveClientIp(final HttpServletRequest request) {
        final String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        final String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    private void writeTooManyRequestsResponse(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final long retryAfterSeconds) throws IOException {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many authentication attempts. Please retry later.");
        problem.setTitle("Too Many Requests");
        problem.setType(URI.create("https://locaflix.dev/problems/rate-limit-exceeded"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now(clock));

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
