package com.locaflix.server.controller;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.dto.HealthStatusResponse;
import com.locaflix.server.dto.HealthStatusResponseBuilder;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1/health")
@RequiredArgsConstructor
public class HealthController {

    private final LocaflixAppProperties appProperties;
    private final Clock clock;

    @GetMapping
    public ResponseEntity<HealthStatusResponse> getHealth() {
        final boolean onVirtualThread = Thread.currentThread().isVirtual();
        log.trace("Health probe served on virtualThread={}", onVirtualThread);

        final HealthStatusResponse body = HealthStatusResponseBuilder.builder()
                .status(HealthStatusResponse.STATUS_UP)
                .serverName(appProperties.serverName())
                .version(appProperties.version())
                .serverTime(Instant.now(clock))
                .virtualThreadsActive(onVirtualThread)
                .build();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(body);
    }
}
