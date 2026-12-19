package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.controller.HealthController;
import com.locaflix.server.dto.HealthStatusResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class HealthControllerUnitTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-19T12:00:00Z");

    @Test
    void shouldReturnUpHealthStatusWithNoStoreHeader_whenHealthEndpointIsInvoked() {
        // Given
        final LocaflixAppProperties properties = new LocaflixAppProperties("0.1.0-TEST", "Locaflix Test Server");
        final Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        final HealthController controller = new HealthController(properties, fixedClock);

        // When
        final ResponseEntity<HealthStatusResponse> response = controller.getHealth();

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).contains("no-store");
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(HealthStatusResponse.STATUS_UP);
        assertThat(response.getBody().serverName()).isEqualTo("Locaflix Test Server");
        assertThat(response.getBody().version()).isEqualTo("0.1.0-TEST");
        assertThat(response.getBody().serverTime()).isEqualTo(FIXED_INSTANT);
    }

    @Test
    void shouldRejectNullFields_whenConstructingHealthStatusResponse() {
        // Given / When / Then
        assertThatThrownBy(() -> new HealthStatusResponse(null, "Server", "1.0.0", FIXED_INSTANT, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("status");
    }
}
