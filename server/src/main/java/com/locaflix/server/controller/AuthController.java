package com.locaflix.server.controller;

import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.RefreshTokenRequest;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.exception.InvalidCredentialsException;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.security.StreamTokenService;
import com.locaflix.server.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final StreamTokenService streamTokenService;

    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody final LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthTokenResponse> refresh(@Valid @RequestBody final RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileDto> me(@AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Authentication required.");
        }
        return ResponseEntity.ok(authService.getProfile(principal.userId()));
    }

    @PostMapping("/stream-token")
    public ResponseEntity<StreamTokenResponse> issueStreamToken(
            @Valid @RequestBody final StreamTokenRequest request,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Authentication required.");
        }
        return ResponseEntity.ok(streamTokenService.issueStreamToken(principal.userId(), request.mediaId()));
    }
}
