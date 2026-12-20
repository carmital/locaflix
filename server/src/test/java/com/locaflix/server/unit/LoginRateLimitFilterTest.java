package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.security.LoginRateLimitFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

class LoginRateLimitFilterTest {

    @Test
    void shouldReturn429WithRetryAfterHeaderWhenLimitExceededAndRecoverAfterWindow() throws Exception {
        // Given
        final AtomicReference<Instant> currentInstant = new AtomicReference<>(Instant.parse("2026-12-19T12:00:00Z"));
        final Clock mutableClock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(final ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return currentInstant.get();
            }
        };

        final LocaflixSecurityProperties props = new LocaflixSecurityProperties(
                "rate-limit-test-secret-key-at-least-32-bytes",
                3600L, 604800L, 14400L, 3, 60L,
                "admin", "pass", "Admin", "http://localhost:8080", "", List.of(), List.of());
        final LoginRateLimitFilter filter = new LoginRateLimitFilter(props, mutableClock, new ObjectMapper());

        // When: 3 allowed attempts
        for (int i = 0; i < 3; i++) {
            final MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            req.setRemoteAddr("192.168.1.99");
            final MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        // 4th attempt within window -> 429
        final MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        blockedReq.setRemoteAddr("192.168.1.99");
        final MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());

        // Advance clock past 60s window -> allowed again
        currentInstant.set(currentInstant.get().plusSeconds(61));
        final MockHttpServletRequest recoveredReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        recoveredReq.setRemoteAddr("192.168.1.99");
        final MockHttpServletResponse recoveredRes = new MockHttpServletResponse();
        filter.doFilter(recoveredReq, recoveredRes, new MockFilterChain());

        // Then
        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getHeader("Retry-After")).isEqualTo("60");
        assertThat(blockedRes.getContentAsString()).contains("Too Many Requests");
        assertThat(recoveredRes.getStatus()).isEqualTo(200);
    }

    @Test
    void shouldIsolateRateLimitBucketsAcrossLoginAndDeviceCodeEndpoints_whenSameClientIpCallsBoth() throws Exception {
        // Given
        final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC);
        final LocaflixSecurityProperties props = new LocaflixSecurityProperties(
                "rate-limit-test-secret-key-at-least-32-bytes",
                3600L, 604800L, 14400L, 2, 60L,
                "admin", "pass", "Admin", "http://localhost:8080", "", List.of(), List.of());
        final LoginRateLimitFilter filter = new LoginRateLimitFilter(props, fixedClock, new ObjectMapper());

        // When: exhaust /api/v1/auth/login bucket for 192.168.1.55
        for (int i = 0; i < 2; i++) {
            final MockHttpServletRequest loginReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            loginReq.setRemoteAddr("192.168.1.55");
            final MockHttpServletResponse loginRes = new MockHttpServletResponse();
            filter.doFilter(loginReq, loginRes, new MockFilterChain());
            assertThat(loginRes.getStatus()).isEqualTo(200);
        }
        final MockHttpServletRequest blockedLogin = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        blockedLogin.setRemoteAddr("192.168.1.55");
        final MockHttpServletResponse blockedLoginRes = new MockHttpServletResponse();
        filter.doFilter(blockedLogin, blockedLoginRes, new MockFilterChain());

        // Device-code endpoint from the same IP should still be allowed
        final MockHttpServletRequest deviceCodeReq = new MockHttpServletRequest("POST", "/api/v1/auth/device-code");
        deviceCodeReq.setRemoteAddr("192.168.1.55");
        final MockHttpServletResponse deviceCodeRes = new MockHttpServletResponse();
        filter.doFilter(deviceCodeReq, deviceCodeRes, new MockFilterChain());

        // Then
        assertThat(blockedLoginRes.getStatus()).isEqualTo(429);
        assertThat(deviceCodeRes.getStatus()).isEqualTo(200);
    }
}
