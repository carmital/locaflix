package com.locaflix.server.controller;

import com.locaflix.server.domain.ArtworkType;
import com.locaflix.server.dto.BinaryMediaResource;
import com.locaflix.server.security.StreamTokenAuthenticationFilter;
import com.locaflix.server.service.ArtworkService;
import com.locaflix.server.service.StoryboardService;
import com.locaflix.server.service.SubtitleService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media/{id}")
@RequiredArgsConstructor
public class ArtworkAndStoryboardController {

    private final ArtworkService artworkService;
    private final StoryboardService storyboardService;

    @GetMapping("/artwork/{type}")
    public ResponseEntity<Resource> getArtwork(
            @PathVariable("id") final Long mediaId,
            @PathVariable("type") final String type) {
        final ArtworkType artworkType = ArtworkType.fromPathSegment(type);
        final BinaryMediaResource artwork = artworkService.loadArtwork(mediaId, artworkType);
        final boolean isFallbackSvg = ArtworkService.MEDIA_TYPE_SVG.equals(artwork.contentType());
        final CacheControl cacheControl = isFallbackSvg
                ? CacheControl.noStore()
                : CacheControl.noCache().mustRevalidate();
        final String eTag = "\"" + artwork.contentType().getSubtype() + "-" + artwork.contentLength() + "\"";
        return ResponseEntity.ok()
                .contentType(artwork.contentType())
                .contentLength(artwork.contentLength())
                .cacheControl(cacheControl)
                .eTag(eTag)
                .body(artwork.resource());
    }

    @GetMapping("/storyboard.vtt")
    public ResponseEntity<String> getStoryboardVtt(
            @PathVariable("id") final Long mediaId,
            @RequestParam(value = StreamTokenAuthenticationFilter.STREAM_TOKEN_PARAM, required = false)
            final String streamToken) {
        final String vtt = storyboardService.generateStoryboardVtt(mediaId, streamToken);
        return ResponseEntity.ok()
                .contentType(SubtitleService.MEDIA_TYPE_WEBVTT)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)))
                .body(vtt);
    }

    @GetMapping("/storyboard.jpg")
    public ResponseEntity<Resource> getStoryboardSprite(
            @PathVariable("id") final Long mediaId) {
        final BinaryMediaResource sprite = storyboardService.loadOrGenerateSpriteSheet(mediaId);
        return ResponseEntity.ok()
                .contentType(sprite.contentType())
                .contentLength(sprite.contentLength())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(24)))
                .body(sprite.resource());
    }
}
