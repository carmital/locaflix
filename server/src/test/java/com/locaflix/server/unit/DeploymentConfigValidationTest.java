package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class DeploymentConfigValidationTest {

    private static Path repoRoot() {
        final Path cwd = Path.of("").toAbsolutePath().normalize();
        if (Files.exists(cwd.resolve("Dockerfile"))) {
            return cwd;
        }
        return cwd.getParent();
    }

    @Test
    void shouldDefineMultiStageJava25DockerfileWithFfmpegNonRootUserAndHealthcheck() throws Exception {
        // Given
        final Path dockerfile = repoRoot().resolve("Dockerfile");

        // When
        final String content = Files.readString(dockerfile);

        // Then
        assertThat(content)
                .contains("FROM node:24-alpine AS web-builder")
                .contains("eclipse-temurin:25")
                .contains("ffmpeg")
                .contains("USER locaflix")
                .contains("--enable-preview")
                .contains("HEALTHCHECK")
                .contains("/api/v1/health");
    }

    @Test
    void shouldDefineDockerComposeCloudflaredAndCaddyConfigsWithoutHardcodedSecrets() throws Exception {
        // Given
        final Path root = repoRoot();
        final String compose = Files.readString(root.resolve("docker-compose.yml"));
        final String cloudflared = Files.readString(root.resolve("infra/cloudflared/config.example.yml"));
        final String caddy = Files.readString(root.resolve("infra/caddy/Caddyfile"));

        // Then
        assertThat(compose)
                .contains("LOCAFLIX_JWT_SECRET: \"${LOCAFLIX_JWT_SECRET:?")
                .contains("profiles: [\"tunnel\"]")
                .contains("profiles: [\"caddy\"]")
                .contains("/api/v1/health");

        assertThat(cloudflared)
                .contains("service: http://locaflix:8080")
                .contains("http_status:404");

        assertThat(caddy)
                .contains("reverse_proxy locaflix:8080")
                .contains("flush_interval -1")
                .contains("Access-Control-Allow-Private-Network");
    }
}
