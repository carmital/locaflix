package com.locaflix.server.controller;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.service.PlaybackService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/playback")
@RequiredArgsConstructor
public class PlaybackController {

    private final PlaybackService playbackService;

    @PostMapping("/progress")
    public ResponseEntity<PlaybackProgressDto> recordProgress(
            @Valid @RequestBody final PlaybackHeartbeatRequest request,
            @RequestHeader(value = LocaflixHeaders.HEADER_USER_ID, required = false) final Long headerUserId,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final Long resolvedUserId = principal != null ? principal.userId() : headerUserId;
        return ResponseEntity.ok(playbackService.recordHeartbeat(resolvedUserId, request, platform));
    }

    @GetMapping("/continue-watching")
    public ResponseEntity<List<MediaItemDto>> getContinueWatching(
            @RequestHeader(value = LocaflixHeaders.HEADER_USER_ID, required = false) final Long headerUserId,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final Long resolvedUserId = principal != null ? principal.userId() : headerUserId;
        return ResponseEntity.ok(playbackService.getContinueWatching(resolvedUserId, platform, isLan));
    }
}
