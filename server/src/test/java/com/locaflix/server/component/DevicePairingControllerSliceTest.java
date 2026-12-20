package com.locaflix.server.component;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.DevicePairingController;
import com.locaflix.server.dto.DeviceCodeResponseBuilder;
import com.locaflix.server.dto.UserProfileDtoBuilder;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.DevicePairingService;
import com.locaflix.server.service.DevicePollOutcome;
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
        controllers = DevicePairingController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, DevicePairingControllerSliceTest.SliceConfig.class})
class DevicePairingControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DevicePairingService devicePairingService;

    @Test
    void shouldReturnDeviceCodeAndQrPayload_whenCallingDeviceCodeEndpoint() throws Exception {
        // Given
        when(devicePairingService.initiatePairing(any())).thenReturn(DeviceCodeResponseBuilder.builder()
                .deviceCode("secret-dev-code")
                .userCode("842-910")
                .qrPayload("locaflix://pair?code=842910")
                .expiresInSeconds(300L)
                .pollIntervalSeconds(3)
                .build());

        // When / Then
        mockMvc.perform(post("/api/v1/auth/device-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"platform": "APPLE_TV", "deviceName": "Living Room Apple TV"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userCode").value("842-910"))
                .andExpect(jsonPath("$.qrPayload").value("locaflix://pair?code=842910"));
    }

    @Test
    void shouldReturn202Pending200ApprovedAnd410Expired_whenPollingDeviceCode() throws Exception {
        // Given
        when(devicePairingService.pollPairing("pending-code")).thenReturn(new DevicePollOutcome.Pending());
        when(devicePairingService.pollPairing("approved-code")).thenReturn(new DevicePollOutcome.Approved(
                "tv-jwt", "tv-refresh", 2592000L,
                UserProfileDtoBuilder.builder().id(1L).username("admin").displayName("Admin").role("ADMIN").build(),
                "http://192.168.1.50:8080", "https://stream.locaflix.test"));
        when(devicePairingService.pollPairing("expired-code"))
                .thenReturn(new DevicePollOutcome.Expired("Pairing code expired"));

        // When / Then
        mockMvc.perform(post("/api/v1/auth/device-poll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceCode": "pending-code"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/v1/auth/device-poll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceCode": "approved-code"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.accessToken").value("tv-jwt"))
                .andExpect(jsonPath("$.localServerUrl").value("http://192.168.1.50:8080"));

        mockMvc.perform(post("/api/v1/auth/device-poll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceCode": "expired-code"}
                                """))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.title").value("Pairing Code Expired"));
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC);
        }
    }
}
