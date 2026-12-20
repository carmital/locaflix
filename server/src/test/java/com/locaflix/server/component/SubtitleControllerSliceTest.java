package com.locaflix.server.component;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.SubtitleController;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.service.SubtitleService;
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
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = SubtitleController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SubtitleControllerSliceTest.SliceConfig.class})
class SubtitleControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SubtitleService subtitleService;

    @Test
    void shouldReturnWebVttWithTextVttContentType_whenTrackExists() throws Exception {
        // Given
        final String vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:03.000\nWelcome to Locaflix\n";
        when(subtitleService.loadWebVtt(10L, 2)).thenReturn(vtt);

        // When / Then
        mockMvc.perform(get("/api/v1/media/10/subtitles/2"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/vtt")))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("UTF-8")))
                .andExpect(content().string(vtt));
    }

    @Test
    void shouldReturn404ProblemDetail_whenSubtitleTrackDoesNotExist() throws Exception {
        // Given
        when(subtitleService.loadWebVtt(10L, 99))
                .thenThrow(new ResourceNotFoundException("Subtitle track not found: mediaId=10, trackIndex=99"));

        // When / Then
        mockMvc.perform(get("/api/v1/media/10/subtitles/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-20T00:00:00Z"), ZoneOffset.UTC);
        }
    }
}
