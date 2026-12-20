package com.locaflix.server.component;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.LocaflixHeaders;
import com.locaflix.server.controller.PlaybackController;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.dto.PlaybackProgressDtoBuilder;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.PlaybackService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = PlaybackController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, PlaybackControllerSliceTest.SliceConfig.class})
class PlaybackControllerSliceTest {

    private static final Instant FIXED_TIME = Instant.parse("2026-12-19T18:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlaybackService playbackService;

    @Test
    void shouldAcceptValidHeartbeatAndReturnProgressDto_whenPostingPlaybackProgress() throws Exception {
        // Given
        final PlaybackHeartbeatRequest expectedReq = new PlaybackHeartbeatRequest(42L, 1200.0, 3600.0);
        final PlaybackProgressDto dto = PlaybackProgressDtoBuilder.builder()
                .mediaId(42L)
                .positionSeconds(1200.0)
                .durationSeconds(3600.0)
                .progressPercent(33.33)
                .completed(false)
                .lastClientPlatform(ClientPlatform.ANDROID_TV)
                .updatedAt(FIXED_TIME)
                .nextEpisodeMediaId(null)
                .build();

        when(playbackService.recordHeartbeat(eq(1L), eq(expectedReq), eq(ClientPlatform.ANDROID_TV))).thenReturn(dto);

        // When / Then
        mockMvc.perform(post("/api/v1/playback/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(LocaflixHeaders.HEADER_USER_ID, "1")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "ANDROID_TV")
                        .content("""
                                {"mediaId": 42, "positionSeconds": 1200.0, "durationSeconds": 3600.0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaId").value(42))
                .andExpect(jsonPath("$.progressPercent").value(33.33))
                .andExpect(jsonPath("$.lastClientPlatform").value("ANDROID_TV"));
    }

    @Test
    void shouldReturn400ProblemDetail_whenHeartbeatDurationIsZeroOrPositionIsNegative() throws Exception {
        // Given / When / Then
        mockMvc.perform(post("/api/v1/playback/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(LocaflixHeaders.HEADER_USER_ID, "1")
                        .content("""
                                {"mediaId": 42, "positionSeconds": -10.0, "durationSeconds": 0.0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"));
    }

    @Test
    void shouldReturnContinueWatchingList_whenCallingGetContinueWatching() throws Exception {
        // Given
        when(playbackService.getContinueWatching(1L, ClientPlatform.IOS, true)).thenReturn(List.of());

        // When / Then
        mockMvc.perform(get("/api/v1/playback/continue-watching")
                        .header(LocaflixHeaders.HEADER_USER_ID, "1")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "IOS")
                        .header(LocaflixHeaders.HEADER_NETWORK_MODE, "LAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(FIXED_TIME, ZoneOffset.UTC);
        }
    }
}
