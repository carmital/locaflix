package com.locaflix.server.component;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.AuthController;
import com.locaflix.server.dto.AuthTokenResponseBuilder;
import com.locaflix.server.dto.UserProfileDtoBuilder;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.exception.InvalidCredentialsException;
import com.locaflix.server.security.StreamTokenService;
import com.locaflix.server.service.AuthService;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = AuthController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, AuthControllerSliceTest.SliceConfig.class})
class AuthControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private StreamTokenService streamTokenService;

    @Test
    void shouldReturnTokensAndUserProfile_whenLoginCredentialsAreValid() throws Exception {
        // Given
        final var response = AuthTokenResponseBuilder.builder()
                .accessToken("jwt-access")
                .refreshToken("jwt-refresh")
                .expiresInSeconds(3600L)
                .user(UserProfileDtoBuilder.builder()
                        .id(1L)
                        .username("admin")
                        .displayName("Locaflix Admin")
                        .role("ADMIN")
                        .build())
                .build();
        when(authService.login(any())).thenReturn(response);

        // When / Then
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "admin", "password": "secret"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-access"))
                .andExpect(jsonPath("$.refreshToken").value("jwt-refresh"))
                .andExpect(jsonPath("$.user.username").value("admin"));
    }

    @Test
    void shouldReturn401ProblemDetail_whenCredentialsAreInvalid() throws Exception {
        // Given
        when(authService.login(any())).thenThrow(new InvalidCredentialsException("Invalid username or password."));

        // When / Then
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "admin", "password": "wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void shouldReturn400ProblemDetail_whenLoginPayloadHasBlankFields() throws Exception {
        // Given / When / Then
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "", "password": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"));
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC);
        }
    }
}
