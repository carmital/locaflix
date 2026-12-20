package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.domain.User;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.nio.file.Path;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminConfigIntegrationTest {

    @TempDir
    private static Path tempDir;

    @DynamicPropertySource
    static void overrideProperties(final DynamicPropertyRegistry registry) {
        final String dbUrl = "jdbc:sqlite:" + tempDir.resolve("admin-config-int.db").toAbsolutePath()
                + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON";
        registry.add("spring.datasource.url", () -> dbUrl);
        registry.add("locaflix.media.scratch-dir", () -> tempDir.resolve("scratch").toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldEnforceAdminOnlyAccessAndPersistServerConfigOverridesInSqlite() throws Exception {
        // Given: an ADMIN user (bootstrapped) and a non-admin USER
        final User admin = userRepository.findByUsername("admin").orElseThrow();
        final User member = userRepository.findByUsername("viewer").orElseGet(() -> {
            final User created = new User();
            created.setUsername("viewer");
            created.setDisplayName("Family Viewer");
            created.setPasswordHash(passwordEncoder.encode("viewer-pass"));
            created.setRole(User.ROLE_USER);
            return userRepository.save(created);
        });

        final String adminJwt = jwtTokenProvider.generateAccessToken(admin);
        final String memberJwt = jwtTokenProvider.generateAccessToken(member);

        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/v1/admin/config"))
                .andExpect(status().isUnauthorized());

        // 2. Non-admin MEMBER -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));

        // 3. ADMIN reads initial defaults
        mockMvc.perform(get("/api/v1/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPersistedOverrides").value(false))
                .andExpect(jsonPath("$.jwtSecretMasked").value("********"));

        // 4. ADMIN updates configuration -> persists to SQLite server_settings
        final String updateJson = """
                {
                  "serverName": "Production 4K NAS",
                  "libraryPaths": ["./movies", "./series"],
                  "scratchDir": "%s",
                  "directPlayChunkBytes": 4194304,
                  "watchEnabled": true,
                  "scanBatchSize": 25,
                  "tmdbBaseUrl": "https://api.themoviedb.org/3",
                  "ffmpegBinary": "ffmpeg",
                  "hardwareAccelerationMode": "libx264",
                  "segmentDurationSeconds": 4.0,
                  "idleTimeoutSeconds": 90,
                  "segmentWaitTimeoutMs": 15000,
                  "seekAheadThresholdSegments": 4,
                  "mdnsEnabled": false,
                  "mdnsServiceName": "LocaflixNAS",
                  "localServerUrl": "http://192.168.1.50:8080",
                  "remoteServerUrl": "https://cinema.example.com",
                  "allowedOrigins": ["http://localhost:5173", "https://cinema.example.com"],
                  "jwtExpirationSeconds": 3600,
                  "refreshExpirationSeconds": 604800,
                  "streamTokenExpirationSeconds": 14400,
                  "loginRateLimitMaxAttempts": 12,
                  "loginRateLimitWindowSeconds": 60
                }
                """.formatted(tempDir.resolve("scratch").toAbsolutePath().toString().replace("\\", "\\\\"));

        mockMvc.perform(put("/api/v1/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverName").value("Production 4K NAS"))
                .andExpect(jsonPath("$.scanBatchSize").value(25))
                .andExpect(jsonPath("$.hardwareAccelerationMode").value("libx264"))
                .andExpect(jsonPath("$.hasPersistedOverrides").value(true))
                .andExpect(jsonPath("$.lastUpdatedBy").value("admin"));

        // 5. Subsequent GET reflects persisted values & system-info reflects new server name
        mockMvc.perform(get("/api/v1/admin/system-info")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverName").value("Production 4K NAS"))
                .andExpect(jsonPath("$.totalUsers").value(2));

        // 6. Reset restores startup defaults
        final String resetBody = mockMvc.perform(post("/api/v1/admin/config/reset")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPersistedOverrides").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(resetBody).contains("\"hasPersistedOverrides\":false");
    }
}
