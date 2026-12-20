package com.locaflix.server.component;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.ArtworkAndStoryboardController;
import com.locaflix.server.domain.ArtworkType;
import com.locaflix.server.dto.BinaryMediaResource;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.ArtworkService;
import com.locaflix.server.service.StoryboardService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = ArtworkAndStoryboardController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, ArtworkAndStoryboardControllerSliceTest.SliceConfig.class})
class ArtworkAndStoryboardControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ArtworkService artworkService;

    @MockitoBean
    private StoryboardService storyboardService;

    @Test
    void shouldServePosterSvgStoryboardVttAndSpriteJpegWithExpectedContentTypes_whenRequested() throws Exception {
        // Given
        final byte[] svgBytes = "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".getBytes(StandardCharsets.UTF_8);
        final byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9};
        final String vtt = "WEBVTT\n\n00:00:00.000 --> 00:00:10.000\nstoryboard.jpg?streamToken=tok#xywh=0,0,160,90\n\n";

        when(artworkService.loadArtwork(5L, ArtworkType.POSTER))
                .thenReturn(new BinaryMediaResource(new ByteArrayResource(svgBytes), ArtworkService.MEDIA_TYPE_SVG, svgBytes.length));
        when(storyboardService.generateStoryboardVtt(5L, "tok")).thenReturn(vtt);
        when(storyboardService.loadOrGenerateSpriteSheet(5L))
                .thenReturn(new BinaryMediaResource(new ByteArrayResource(jpegBytes), MediaType.IMAGE_JPEG, jpegBytes.length));

        // When / Then
        mockMvc.perform(get("/api/v1/media/5/artwork/poster"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("image/svg+xml")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().bytes(svgBytes));

        when(artworkService.loadArtwork(5L, ArtworkType.BACKDROP))
                .thenReturn(new BinaryMediaResource(new ByteArrayResource(jpegBytes), MediaType.IMAGE_JPEG, jpegBytes.length));
        mockMvc.perform(get("/api/v1/media/5/artwork/backdrop"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("image/jpeg")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("must-revalidate")))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andExpect(content().bytes(jpegBytes));

        mockMvc.perform(get("/api/v1/media/5/storyboard.vtt").param("streamToken", "tok"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/vtt")))
                .andExpect(content().string(vtt));

        mockMvc.perform(get("/api/v1/media/5/storyboard.jpg"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("image/jpeg")))
                .andExpect(content().bytes(jpegBytes));
    }

    @Test
    void shouldReturn400BadRequest_whenArtworkTypeIsUnsupported() throws Exception {
        // When / Then
        mockMvc.perform(get("/api/v1/media/5/artwork/invalid-type"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"));
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-20T00:00:00Z"), ZoneOffset.UTC);
        }
    }
}
