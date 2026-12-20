package com.locaflix.server.component;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.HealthController;
import com.locaflix.server.exception.GlobalExceptionHandler;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = HealthController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, HealthControllerSliceTest.SliceTestConfig.class})
class HealthControllerSliceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-19T12:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnJsonHealthPayload_whenGetApiV1HealthIsCalled() throws Exception {
        // Given / When / Then
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.serverName").value("Locaflix Slice Server"))
                .andExpect(jsonPath("$.version").value("0.1.0-SLICE"))
                .andExpect(jsonPath("$.serverTime").value("2026-12-19T12:00:00Z"));
    }

    @Test
    void shouldReturnProblemDetailNotFound_whenUnknownEndpointIsRequested() throws Exception {
        // Given / When / Then
        mockMvc.perform(get("/api/v1/unknown-endpoint"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE)))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Endpoint Not Found"))
                .andExpect(jsonPath("$.instance").value("/api/v1/unknown-endpoint"));
    }

    @TestConfiguration
    static class SliceTestConfig {

        @Bean
        LocaflixAppProperties locaflixAppProperties() {
            return new LocaflixAppProperties("0.1.0-SLICE", "Locaflix Slice Server");
        }

        @Bean
        Clock fixedClock() {
            return Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        }
    }
}
