package com.locaflix.server.controller;

import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LinkedIdentityDto;
import com.locaflix.server.dto.SsoCallbackRequest;
import com.locaflix.server.dto.SsoProviderDto;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.service.SsoAuthService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/sso")
@RequiredArgsConstructor
public class SsoAuthController {

    private final SsoAuthService ssoAuthService;

    @GetMapping("/providers")
    public ResponseEntity<List<SsoProviderDto>> listProviders() {
        return ResponseEntity.ok(ssoAuthService.listProviders());
    }

    @PostMapping("/callback")
    public ResponseEntity<AuthTokenResponse> ssoCallback(
            @Valid @RequestBody final SsoCallbackRequest request) {
        return ResponseEntity.ok(ssoAuthService.authenticateWithSso(request));
    }

    @PostMapping("/link")
    public ResponseEntity<LinkedIdentityDto> linkIdentity(
            @AuthenticationPrincipal final LocaflixUserPrincipal principal,
            @Valid @RequestBody final SsoCallbackRequest request) {
        return ResponseEntity.ok(ssoAuthService.linkIdentity(principal.userId(), request));
    }
}
