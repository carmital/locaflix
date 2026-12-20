package com.locaflix.server.component;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.LibraryController;
import com.locaflix.server.controller.LocaflixHeaders;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.StreamingMode;
import com.locaflix.server.dto.CatalogSectionsResponseBuilder;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.MediaItemDtoBuilder;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.service.CatalogService;
import com.locaflix.server.service.FolderScannerService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = LibraryController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, LibraryControllerSliceTest.SliceConfig.class})
class LibraryControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogService catalogService;

    @MockitoBean
    private FolderScannerService folderScannerService;

    @Test
    void shouldForwardPlatformAndNetworkHeaders_whenGettingMediaDetail() throws Exception {
        // Given
        final MediaItemDto dto = MediaItemDtoBuilder.builder()
                .id(42L)
                .mediaType(MediaType.MOVIE)
                .title("Blade Runner 2049")
                .containerFormat("mkv")
                .videoCodec("hevc")
                .hdrFormat(HdrFormat.HDR10)
                .audioCodec("truehd")
                .audioChannels(8)
                .width(3840)
                .height(2160)
                .resolutionBadge("4K Ultra HD")
                .durationSeconds(9800.0)
                .genres(List.of("Sci-Fi"))
                .streamingMode(StreamingMode.DIRECT_STREAM_REMUX)
                .streamUrl("/api/v1/media/42/hls/master.m3u8?mode=remux")
                .subtitles(List.of())
                .build();

        when(catalogService.getMediaDetail(42L, 7L, ClientPlatform.APPLE_TV, true)).thenReturn(dto);

        // When / Then
        mockMvc.perform(get("/api/v1/media/42")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "APPLE_TV")
                        .header(LocaflixHeaders.HEADER_NETWORK_MODE, "LAN")
                        .header(LocaflixHeaders.HEADER_USER_ID, "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.streamingMode").value("DIRECT_STREAM_REMUX"))
                .andExpect(jsonPath("$.streamUrl").value("/api/v1/media/42/hls/master.m3u8?mode=remux"));
    }

    @Test
    void shouldReturn202AcceptedWithIndexedCount_whenTriggeringLibraryScan() throws Exception {
        // Given
        when(folderScannerService.scanConfiguredLibraries()).thenReturn(14);

        // When / Then
        mockMvc.perform(post("/api/v1/library/scan"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.indexedCount").value(14));
    }

    @Test
    void shouldReturnSectionsAndHandleMissingSeries404_whenCallingCatalogEndpoints() throws Exception {
        // Given
        when(catalogService.getCatalogSections(null, "dune", null, ClientPlatform.WEB, false))
                .thenReturn(CatalogSectionsResponseBuilder.builder()
                        .featuredHero(null)
                        .continueWatching(List.of())
                        .rows(List.of())
                        .build());
        when(catalogService.getSeriesDetail(404L, null, ClientPlatform.WEB, true))
                .thenThrow(new ResourceNotFoundException("Series not found: 404"));

        // When / Then
        mockMvc.perform(get("/api/v1/library/sections")
                        .param("search", "dune")
                        .header(LocaflixHeaders.HEADER_NETWORK_MODE, "WAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows").isArray());

        mockMvc.perform(get("/api/v1/series/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC);
        }
    }
}
