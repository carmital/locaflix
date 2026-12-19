package com.locaflix.server.controller;

import com.locaflix.server.dto.DirectPlayResource;
import com.locaflix.server.service.MediaStreamingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
public class MediaStreamController {

    private static final String ACCEPT_RANGES_BYTES = "bytes";

    private final MediaStreamingService mediaStreamingService;

    @GetMapping("/{id}/stream")
    public ResponseEntity<ResourceRegion> streamMedia(
            @PathVariable("id") final Long id,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) final String rangeHeader) {
        log.trace("Direct Play stream request mediaId={} range={}", id, rangeHeader);
        final DirectPlayResource directPlay = mediaStreamingService.prepareDirectPlayStream(id, rangeHeader);

        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .header(HttpHeaders.ACCEPT_RANGES, ACCEPT_RANGES_BYTES)
                .contentType(directPlay.contentType())
                .body(directPlay.region());
    }
}
