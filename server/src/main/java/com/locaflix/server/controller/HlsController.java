package com.locaflix.server.controller;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.dto.HlsSegmentResource;
import com.locaflix.server.security.StreamTokenAuthenticationFilter;
import com.locaflix.server.service.HlsStreamingService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1/media/{id}/hls")
@RequiredArgsConstructor
public class HlsController {

    private final HlsStreamingService hlsStreamingService;

    @GetMapping("/master.m3u8")
    public ResponseEntity<String> getMasterPlaylist(
            @PathVariable("id") final Long mediaId,
            @RequestParam(value = "mode", required = false) final String mode,
            @RequestParam(value = "segmentType", required = false) final String segmentType,
            @RequestParam(value = StreamTokenAuthenticationFilter.STREAM_TOKEN_PARAM, required = false)
            final String streamToken,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final String playlist = hlsStreamingService.buildMasterPlaylist(
                mediaId, mode, segmentType, platform, isLan, streamToken);

        return ResponseEntity.ok()
                .contentType(HlsStreamingService.MEDIA_TYPE_M3U8)
                .cacheControl(CacheControl.noCache())
                .body(playlist);
    }

    @GetMapping("/{quality}/index.m3u8")
    public ResponseEntity<String> getVariantPlaylist(
            @PathVariable("id") final Long mediaId,
            @PathVariable("quality") final String quality,
            @RequestParam(value = "mode", required = false) final String mode,
            @RequestParam(value = "segmentType", required = false) final String segmentType,
            @RequestParam(value = StreamTokenAuthenticationFilter.STREAM_TOKEN_PARAM, required = false)
            final String streamToken,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final String playlist = hlsStreamingService.buildVariantPlaylist(
                mediaId, quality, mode, segmentType, platform, isLan, streamToken);

        return ResponseEntity.ok()
                .contentType(HlsStreamingService.MEDIA_TYPE_M3U8)
                .cacheControl(CacheControl.noCache())
                .body(playlist);
    }

    @GetMapping("/{quality}/init.mp4")
    public ResponseEntity<Resource> getInitFragment(
            @PathVariable("id") final Long mediaId,
            @PathVariable("quality") final String quality,
            @RequestParam(value = "mode", required = false) final String mode,
            @RequestParam(value = "segmentType", required = false) final String segmentType,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final HlsSegmentResource initSegment = hlsStreamingService.loadInitFragment(
                mediaId, quality, mode, segmentType, platform, isLan);

        return ResponseEntity.ok()
                .contentType(initSegment.contentType())
                .contentLength(initSegment.contentLength())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)))
                .body(initSegment.resource());
    }

    @GetMapping("/{quality}/{segment}")
    public ResponseEntity<Resource> getSegment(
            @PathVariable("id") final Long mediaId,
            @PathVariable("quality") final String quality,
            @PathVariable("segment") final String segment,
            @RequestParam(value = "mode", required = false) final String mode,
            @RequestParam(value = "segmentType", required = false) final String segmentType,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final HlsSegmentResource mediaSegment = hlsStreamingService.loadMediaSegment(
                mediaId, quality, segment, mode, segmentType, platform, isLan);

        return ResponseEntity.ok()
                .contentType(mediaSegment.contentType())
                .contentLength(mediaSegment.contentLength())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)))
                .body(mediaSegment.resource());
    }
}
