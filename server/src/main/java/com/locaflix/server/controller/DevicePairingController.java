package com.locaflix.server.controller;

import com.locaflix.server.dto.DeviceActivateRequest;
import com.locaflix.server.dto.DeviceActivateResponse;
import com.locaflix.server.dto.DeviceCodeRequest;
import com.locaflix.server.dto.DeviceCodeResponse;
import com.locaflix.server.dto.DevicePollRequest;
import com.locaflix.server.dto.DevicePollResponse;
import com.locaflix.server.dto.DevicePollResponseBuilder;
import com.locaflix.server.exception.DevicePairingExpiredException;
import com.locaflix.server.exception.InvalidCredentialsException;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.service.DevicePairingService;
import com.locaflix.server.service.DevicePollOutcome;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class DevicePairingController {

    private final DevicePairingService devicePairingService;

    @PostMapping("/device-code")
    public ResponseEntity<DeviceCodeResponse> initiateDeviceCode(
            @Valid @RequestBody final DeviceCodeRequest request) {
        return ResponseEntity.ok(devicePairingService.initiatePairing(request));
    }

    @PostMapping("/device-activate")
    public ResponseEntity<DeviceActivateResponse> activateDevice(
            @Valid @RequestBody final DeviceActivateRequest request,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Authentication required to activate a TV device.");
        }
        return ResponseEntity.ok(devicePairingService.activateDevice(principal.userId(), request.userCode()));
    }

    @PostMapping("/device-poll")
    public ResponseEntity<DevicePollResponse> pollDevice(
            @Valid @RequestBody final DevicePollRequest request) {
        final DevicePollOutcome outcome = devicePairingService.pollPairing(request.deviceCode());
        return switch (outcome) {
            case DevicePollOutcome.Pending _ -> ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(DevicePollResponseBuilder.builder().status("PENDING").build());
            case DevicePollOutcome.Approved(
                    final var accessToken,
                    final var refreshToken,
                    final var expiresIn,
                    final var user,
                    final var localUrl,
                    final var remoteUrl) -> ResponseEntity.ok(DevicePollResponseBuilder.builder()
                    .status("APPROVED")
                    .accessToken(accessToken)
                    .refreshToken(refreshToken)
                    .expiresInSeconds(expiresIn)
                    .user(user)
                    .localServerUrl(localUrl)
                    .remoteServerUrl(remoteUrl)
                    .build());
            case DevicePollOutcome.Expired(final var reason) -> throw new DevicePairingExpiredException(reason);
        };
    }
}
