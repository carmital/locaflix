package com.locaflix.server.controller;

import com.locaflix.server.service.SubtitleService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media/{id}/subtitles")
@RequiredArgsConstructor
public class SubtitleController {

    private final SubtitleService subtitleService;

    @GetMapping("/{trackIndex}")
    public ResponseEntity<String> getSubtitleTrack(
            @PathVariable("id") final Long mediaId,
            @PathVariable("trackIndex") final int trackIndex) {
        final String webVtt = subtitleService.loadWebVtt(mediaId, trackIndex);
        return ResponseEntity.ok()
                .contentType(SubtitleService.MEDIA_TYPE_WEBVTT)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)))
                .body(webVtt);
    }
}
