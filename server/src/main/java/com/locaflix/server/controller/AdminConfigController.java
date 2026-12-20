package com.locaflix.server.controller;

import com.locaflix.server.dto.AdminCacheClearResponse;
import com.locaflix.server.dto.AdminServerConfigDto;
import com.locaflix.server.dto.AdminServerConfigUpdateRequest;
import com.locaflix.server.dto.AdminSystemInfoDto;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.service.AdminConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminConfigController {

    private final AdminConfigService adminConfigService;

    @GetMapping("/config")
    public ResponseEntity<AdminServerConfigDto> getServerConfig() {
        return ResponseEntity.ok(adminConfigService.getEffectiveConfig());
    }

    @PutMapping("/config")
    public ResponseEntity<AdminServerConfigDto> updateServerConfig(
            @Valid @RequestBody final AdminServerConfigUpdateRequest request,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final String actor = principal != null ? principal.username() : "admin";
        return ResponseEntity.ok(adminConfigService.updateConfig(request, actor));
    }

    @PostMapping("/config/reset")
    public ResponseEntity<AdminServerConfigDto> resetServerConfig(
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final String actor = principal != null ? principal.username() : "admin";
        return ResponseEntity.ok(adminConfigService.resetConfig(actor));
    }

    @GetMapping("/system-info")
    public ResponseEntity<AdminSystemInfoDto> getSystemInfo() {
        return ResponseEntity.ok(adminConfigService.getSystemInfo());
    }

    @PostMapping("/cache/clear")
    public ResponseEntity<AdminCacheClearResponse> clearScratchCache(
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final String actor = principal != null ? principal.username() : "admin";
        return ResponseEntity.ok(adminConfigService.clearScratchCache(actor));
    }
}
