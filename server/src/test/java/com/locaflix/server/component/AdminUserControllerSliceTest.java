package com.locaflix.server.component;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.controller.AdminUserController;
import com.locaflix.server.dto.AdminUserDto;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.AdminUserService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AdminUserController.class)
@Import({GlobalExceptionHandler.class, AdminUserControllerSliceTest.TestSecurityConfig.class})
class AdminUserControllerSliceTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class TestSecurityConfig {
        @Bean
        Clock testClock() {
            return Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminUserService adminUserService;

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void shouldReturn200WithUsersList_forAdminUser() throws Exception {
        // Given
        when(adminUserService.listUsers()).thenReturn(List.of(new AdminUserDto(
                1L, "admin", "Admin", "admin@locaflix.dev", "ADMIN", "ACTIVE",
                List.of("MOVIES", "TV_SHOWS", "KIDS"), "ALL", List.of(),
                Instant.parse("2026-12-21T00:00:00Z"))));

        // When & Then
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("admin"))
                .andExpect(jsonPath("$[0].role").value("ADMIN"));
    }

    @Test
    @WithMockUser(username = "member", roles = {"MEMBER"})
    void shouldReturn403Forbidden_forNonAdminUser() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isForbidden());
    }
}
