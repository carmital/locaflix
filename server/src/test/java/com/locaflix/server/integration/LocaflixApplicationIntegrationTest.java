package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.User;
import com.locaflix.server.dto.HealthStatusResponse;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LocaflixApplicationIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldServeHealthProbeOnJava25VirtualThread_whenServerIsRunning() {
        // Given
        final RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .build();

        // When
        final ResponseEntity<HealthStatusResponse> response = client.get()
                .uri("/api/v1/health")
                .retrieve()
                .toEntity(HealthStatusResponse.class);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(HealthStatusResponse.STATUS_UP);
        assertThat(response.getBody().serverName()).isEqualTo("Locaflix Test Server");
        assertThat(response.getBody().version()).isEqualTo("0.1.0-TEST");
        assertThat(response.getBody().virtualThreadsActive()).isTrue();
    }

    @Test
    void shouldReturnRfc9457ProblemDetail_whenRequestingNonExistentEndpoint() {
        // Given
        final User admin = userRepository.findByUsername("admin").orElseThrow();
        final String bearer = "Bearer " + jwtTokenProvider.generateAccessToken(admin);
        final RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultHeader(HttpHeaders.AUTHORIZATION, bearer)
                .build();

        // When
        final ResponseEntity<ProblemDetail> response = client.get()
                .uri("/api/v1/nonexistent")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .contentType(res.getHeaders().getContentType())
                        .body(res.bodyTo(ProblemDetail.class)));

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Endpoint Not Found");
        assertThat(response.getBody().getProperties()).containsKey("timestamp");
    }
}
