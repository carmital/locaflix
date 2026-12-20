package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class OpenApiContractTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static Path repoRoot() {
        final Path cwd = Path.of("").toAbsolutePath().normalize();
        if (Files.exists(cwd.resolve("docs/openapi.json"))) {
            return cwd;
        }
        return cwd.getParent();
    }

    @Test
    void shouldExportValidOpenApi31ContractDocumentingAllCoreEndpointsAndHeaders() throws Exception {
        // Given
        final Path specPath = repoRoot().resolve("docs/openapi.json");
        final String raw = Files.readString(specPath);

        // When
        final JsonNode root = OBJECT_MAPPER.readTree(raw);
        final JsonNode paths = root.path("paths");
        final JsonNode params = root.path("components").path("parameters");

        // Then
        assertThat(root.path("openapi").asString()).isEqualTo("3.1.0");
        assertThat(root.path("info").path("title").asString()).contains("Locaflix");

        assertThat(params.path("ClientPlatformHeader").path("name").asString())
                .isEqualTo("X-Locaflix-Client-Platform");
        assertThat(params.path("NetworkModeHeader").path("name").asString())
                .isEqualTo("X-Locaflix-Network-Mode");

        assertThat(paths.has("/api/v1/health")).isTrue();
        assertThat(paths.has("/api/v1/auth/login")).isTrue();
        assertThat(paths.has("/api/v1/auth/sso/providers")).isTrue();
        assertThat(paths.has("/api/v1/auth/sso/callback")).isTrue();
        assertThat(paths.has("/api/v1/auth/invites/{token}")).isTrue();
        assertThat(paths.has("/api/v1/auth/signup-with-invite")).isTrue();
        assertThat(paths.has("/api/v1/auth/device-code")).isTrue();
        assertThat(paths.has("/api/v1/library/sections")).isTrue();
        assertThat(paths.has("/api/v1/media/{id}/stream")).isTrue();
        assertThat(paths.has("/api/v1/media/{id}/hls/master.m3u8")).isTrue();
        assertThat(paths.has("/api/v1/playback/progress")).isTrue();
        assertThat(paths.has("/api/v1/admin/config")).isTrue();
        assertThat(paths.has("/api/v1/admin/users")).isTrue();
        assertThat(paths.has("/api/v1/admin/invites")).isTrue();
    }
}
