package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.security.CorsPnaFilter;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SecurityCorsPnaIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("cors-pna-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Test
    void shouldReturnPrivateNetworkAccessAndDualOriginCorsHeaders_whenPreflightingFromWanAndLanOrigins() {
        // Given
        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // When 1: WAN HTTPS origin preflight with Private Network Access header
        final ResponseEntity<String> wanPnaPreflight = client.options()
                .uri("/api/v1/health")
                .header(HttpHeaders.ORIGIN, "https://app.locaflix.test")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .header(CorsPnaFilter.HEADER_REQUEST_PRIVATE_NETWORK, "true")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        // When 2: LAN subnet origin preflight requesting Range header + GET exposing Content-Range / Accept-Ranges
        final ResponseEntity<String> lanRangePreflight = client.options()
                .uri("/api/v1/media/1/stream")
                .header(HttpHeaders.ORIGIN, "http://192.168.1.42:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Range, X-Locaflix-Client-Platform")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        final ResponseEntity<String> lanHealthGet = client.get()
                .uri("/api/v1/health")
                .header(HttpHeaders.ORIGIN, "http://192.168.1.42:5173")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        // When 3: Additional RFC1918 172.16-31 and 10.x subnets + untrusted origin
        final ResponseEntity<String> rfc172Preflight = client.options()
                .uri("/api/v1/health")
                .header(HttpHeaders.ORIGIN, "http://172.20.0.15:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        final ResponseEntity<String> rfc10PortlessPreflight = client.options()
                .uri("/api/v1/health")
                .header(HttpHeaders.ORIGIN, "http://10.0.0.12")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        final ResponseEntity<String> evilOriginPreflight = client.options()
                .uri("/api/v1/health")
                .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        // Then
        assertThat(wanPnaPreflight.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(wanPnaPreflight.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo("https://app.locaflix.test");
        assertThat(wanPnaPreflight.getHeaders().getFirst(CorsPnaFilter.HEADER_ALLOW_PRIVATE_NETWORK))
                .isEqualTo("true");

        assertThat(lanRangePreflight.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(lanRangePreflight.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo("http://192.168.1.42:5173");
        assertThat(lanRangePreflight.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
                .contains("Range");

        assertThat(lanHealthGet.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(lanHealthGet.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS))
                .contains("Accept-Ranges")
                .contains("Content-Range");

        assertThat(rfc172Preflight.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rfc172Preflight.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo("http://172.20.0.15:5173");
        assertThat(rfc10PortlessPreflight.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rfc10PortlessPreflight.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo("http://10.0.0.12");

        assertThat(evilOriginPreflight.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }
}
