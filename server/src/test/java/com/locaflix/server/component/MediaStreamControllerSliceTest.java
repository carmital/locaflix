package com.locaflix.server.component;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.MediaStreamController;
import com.locaflix.server.dto.DirectPlayResource;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.exception.RangeNotSatisfiableException;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.service.MediaStreamingService;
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
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = MediaStreamController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, MediaStreamControllerSliceTest.SliceConfig.class})
class MediaStreamControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MediaStreamingService mediaStreamingService;

    @Test
    void shouldReturn206PartialContentWithAcceptRangesAndContentRange_whenStreamingMedia() throws Exception {
        // Given
        final byte[] payload = "0123456789ABCDEF".getBytes(StandardCharsets.UTF_8);
        final ResourceRegion region = new ResourceRegion(new ByteArrayResource(payload), 0, 8);
        when(mediaStreamingService.prepareDirectPlayStream(42L, "bytes=0-7"))
                .thenReturn(new DirectPlayResource(region, MediaType.parseMediaType("video/mp4"), payload.length));

        // When / Then
        mockMvc.perform(get("/api/v1/media/42/stream").header(HttpHeaders.RANGE, "bytes=0-7"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-7/16"))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("video/mp4")))
                .andExpect(content().bytes("01234567".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void shouldReturn416WithContentRangeHeader_whenRangeIsNotSatisfiable() throws Exception {
        // Given
        when(mediaStreamingService.prepareDirectPlayStream(42L, "bytes=999999-"))
                .thenThrow(new RangeNotSatisfiableException("Range exceeds content length", 1024L));

        // When / Then
        mockMvc.perform(get("/api/v1/media/42/stream").header(HttpHeaders.RANGE, "bytes=999999-"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes */1024"))
                .andExpect(jsonPath("$.title").value("Requested Range Not Satisfiable"));
    }

    @Test
    void shouldReturn404ProblemDetail_whenMediaIdDoesNotExist() throws Exception {
        // Given
        when(mediaStreamingService.prepareDirectPlayStream(999L, null))
                .thenThrow(new ResourceNotFoundException("Media item not found: 999"));

        // When / Then
        mockMvc.perform(get("/api/v1/media/999/stream"))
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
