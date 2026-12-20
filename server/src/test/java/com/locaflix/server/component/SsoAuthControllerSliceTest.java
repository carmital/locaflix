package com.locaflix.server.component;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.controller.SsoAuthController;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.SsoProviderDto;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.SsoAuthService;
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
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = SsoAuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SsoAuthControllerSliceTest.TestClockConfig.class})
class SsoAuthControllerSliceTest {

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        Clock testClock() {
            return Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SsoAuthService ssoAuthService;

    @Test
    void shouldListEnabledSsoProvidersAndExchangeSsoCallbackForJwt() throws Exception {
        // Given
        when(ssoAuthService.listProviders()).thenReturn(List.of(
                new SsoProviderDto("GOOGLE", "Google", "google-cid", "https://accounts.google.com/o/oauth2/v2/auth", true),
                new SsoProviderDto("APPLE", "Apple", "apple-cid", "https://appleid.apple.com/auth/authorize", true)));

        when(ssoAuthService.authenticateWithSso(any())).thenReturn(new AuthTokenResponse(
                "jwt-sso-access",
                "jwt-sso-refresh",
                3600L,
                new UserProfileDto(5L, "alice", "Alice", "MEMBER")));

        // When & Then
        mockMvc.perform(get("/api/v1/auth/sso/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].provider").value("GOOGLE"))
                .andExpect(jsonPath("$[1].provider").value("APPLE"));

        mockMvc.perform(post("/api/v1/auth/sso/callback")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"GOOGLE\",\"idToken\":\"fake.id.token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-sso-access"))
                .andExpect(jsonPath("$.user.username").value("alice"));
    }
}
