package com.locaflix.server.controller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class OpenApiSpecController {

    private static final String CLASSPATH_SPEC = "openapi/openapi.json";

    @GetMapping(value = "/openapi.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> getOpenApiSpec() throws IOException {
        final ClassPathResource classpathResource = new ClassPathResource(CLASSPATH_SPEC);
        if (classpathResource.exists()) {
            try (InputStream is = classpathResource.getInputStream()) {
                return ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new String(is.readAllBytes(), StandardCharsets.UTF_8));
            }
        }

        final Path repoDoc = resolveRepoDoc();
        if (repoDoc != null && Files.isRegularFile(repoDoc)) {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Files.readString(repoDoc, StandardCharsets.UTF_8));
        }

        return ResponseEntity.notFound().build();
    }

    private static Path resolveRepoDoc() {
        final Path cwd = Path.of("").toAbsolutePath().normalize();
        final Path direct = cwd.resolve("docs/openapi.json");
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        final Path parent = cwd.getParent();
        return parent != null ? parent.resolve("docs/openapi.json") : null;
    }
}
