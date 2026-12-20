package com.locaflix.server.component;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.AdminConfigController;
import com.locaflix.server.dto.AdminCacheClearResponse;
import com.locaflix.server.dto.AdminServerConfigDto;
import com.locaflix.server.dto.AdminServerConfigDtoBuilder;
import com.locaflix.server.dto.AdminSystemInfoDto;
import com.locaflix.server.dto.AdminSystemInfoDtoBuilder;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.AdminConfigService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = AdminConfigController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@Import({GlobalExceptionHandler.class, AdminConfigControllerSliceTest.SliceConfig.class})
class AdminConfigControllerSliceTest {

    private static final Instant FIXED_TIME = Instant.parse("2026-12-20T18:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminConfigService adminConfigService;

    @Test
    void shouldAllowAdminUserToReadConfigSystemInfoAndClearCache_whenRoleIsAdmin() throws Exception {
        // Given
        final AdminServerConfigDto config = AdminServerConfigDtoBuilder.builder()
                .serverName("Locaflix Admin NAS")
                .libraryPaths(List.of("./movies"))
                .scratchDir("./data/scratch")
                .directPlayChunkBytes(4_194_304L)
                .watchEnabled(true)
                .scanBatchSize(50)
                .tmdbConfigured(false)
                .tmdbBaseUrl("https://api.themoviedb.org/3")
                .ffmpegBinary("ffmpeg")
                .hardwareAccelerationMode("auto")
                .segmentDurationSeconds(3.0)
                .idleTimeoutSeconds(60L)
                .segmentWaitTimeoutMs(15_000L)
                .seekAheadThresholdSegments(4)
                .mdnsEnabled(true)
                .mdnsServiceName("Locaflix")
                .localServerUrl("http://localhost:8080")
                .remoteServerUrl("")
                .allowedOrigins(List.of("http://localhost:5173"))
                .jwtExpirationSeconds(3600L)
                .refreshExpirationSeconds(604_800L)
                .streamTokenExpirationSeconds(14_400L)
                .loginRateLimitMaxAttempts(10)
                .loginRateLimitWindowSeconds(60L)
                .jwtSecretMasked("********")
                .hasPersistedOverrides(false)
                .build();
        final AdminSystemInfoDto sysInfo = AdminSystemInfoDtoBuilder.builder()
                .serverName("Locaflix Admin NAS")
                .serverVersion("0.1.0")
                .javaVersion("25.0.5")
                .osName("Windows")
                .osArch("amd64")
                .virtualThreadsActive(true)
                .activeEncoder("libx264")
                .activeTranscodeSessions(0)
                .totalMediaItems(11L)
                .totalUsers(2L)
                .scratchDir("./data/scratch")
                .scratchBytesUsed(1024L)
                .artworkCacheBytesUsed(512L)
                .storyboardCacheBytesUsed(512L)
                .serverTime(FIXED_TIME)
                .build();

        when(adminConfigService.getEffectiveConfig()).thenReturn(config);
        when(adminConfigService.getSystemInfo()).thenReturn(sysInfo);
        when(adminConfigService.clearScratchCache("admin"))
                .thenReturn(new AdminCacheClearResponse(3, 2048L, FIXED_TIME));

        // When / Then
        mockMvc.perform(get("/api/v1/admin/config").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverName").value("Locaflix Admin NAS"))
                .andExpect(jsonPath("$.jwtSecretMasked").value("********"));

        mockMvc.perform(get("/api/v1/admin/system-info").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeEncoder").value("libx264"))
                .andExpect(jsonPath("$.totalMediaItems").value(11));

        mockMvc.perform(post("/api/v1/admin/cache/clear").with(csrf()).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedFiles").value(3));
    }

    @Test
    void shouldReturn403Forbidden_whenMemberOrKidAccessesAdminConfigEndpoints() throws Exception {
        // When / Then
        mockMvc.perform(get("/api/v1/admin/config").with(user("family").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));

        mockMvc.perform(get("/api/v1/admin/system-info").with(user("kid").roles("KID")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @TestConfiguration
    @EnableMethodSecurity
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(FIXED_TIME, ZoneOffset.UTC);
        }
    }
}
