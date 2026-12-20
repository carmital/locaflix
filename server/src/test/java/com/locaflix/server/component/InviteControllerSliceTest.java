package com.locaflix.server.component;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.controller.InviteSignupController;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.PublicInviteInfoDto;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.exception.InviteInvalidException;
import com.locaflix.server.service.InviteService;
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

@WebMvcTest(controllers = InviteSignupController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, InviteControllerSliceTest.TestClockConfig.class})
class InviteControllerSliceTest {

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
    private InviteService inviteService;

    @Test
    void shouldReturnPublicInviteInfoAnd410OnExpiredInviteAnd201OnSignup() throws Exception {
        // Given
        when(inviteService.inspectInvite("valid-tok")).thenReturn(new PublicInviteInfoDto(
                "MEMBER", List.of("MOVIES"), "ALL", "Movie Night", Instant.parse("2026-12-22T12:00:00Z"), 1, List.of()));
        when(inviteService.inspectInvite("expired-tok"))
                .thenThrow(new InviteInvalidException("This invite link has expired."));
        when(inviteService.signupWithInvite(any())).thenReturn(new AuthTokenResponse(
                "jwt-new", "ref-new", 3600L, new UserProfileDto(12L, "maya", "Maya", "MEMBER", List.of("MOVIES"), "ALL")));

        // When & Then
        mockMvc.perform(get("/api/v1/auth/invites/valid-tok"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedRole").value("MEMBER"))
                .andExpect(jsonPath("$.allowedContentScopes[0]").value("MOVIES"));

        mockMvc.perform(get("/api/v1/auth/invites/expired-tok"))
                .andExpect(status().isGone());

        mockMvc.perform(post("/api/v1/auth/signup-with-invite")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "inviteToken": "valid-tok",
                                  "username": "maya",
                                  "displayName": "Maya",
                                  "password": "password1234"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("jwt-new"))
                .andExpect(jsonPath("$.user.allowedContentScopes[0]").value("MOVIES"));
    }
}
