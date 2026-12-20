package com.locaflix.server.controller;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.dto.CatalogSectionsResponse;
import com.locaflix.server.dto.LibraryScanResponse;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.SeriesDetailDto;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.service.CatalogService;
import com.locaflix.server.service.FolderScannerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class LibraryController {

    private final CatalogService catalogService;
    private final FolderScannerService folderScannerService;

    @GetMapping("/library/sections")
    public ResponseEntity<CatalogSectionsResponse> getLibrarySections(
            @RequestParam(value = "search", required = false) final String search,
            @RequestParam(value = "genre", required = false) final String genre,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_USER_ID, required = false) final Long headerUserId,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final Long resolvedUserId = principal != null ? principal.userId() : headerUserId;
        return ResponseEntity.ok(catalogService.getCatalogSections(resolvedUserId, search, genre, platform, isLan));
    }

    @PostMapping("/library/scan")
    public ResponseEntity<LibraryScanResponse> triggerLibraryScan() {
        final int indexedCount = folderScannerService.scanConfiguredLibraries();
        log.info("Manual library scan completed indexedCount={}", indexedCount);
        return ResponseEntity.accepted().body(new LibraryScanResponse(indexedCount));
    }

    @GetMapping("/media/{id}")
    public ResponseEntity<MediaItemDto> getMediaDetail(
            @PathVariable("id") final Long id,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_USER_ID, required = false) final Long headerUserId,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final Long resolvedUserId = principal != null ? principal.userId() : headerUserId;
        return ResponseEntity.ok(catalogService.getMediaDetail(id, resolvedUserId, platform, isLan));
    }

    @GetMapping("/series/{id}")
    public ResponseEntity<SeriesDetailDto> getSeriesDetail(
            @PathVariable("id") final Long id,
            @RequestHeader(value = LocaflixHeaders.HEADER_CLIENT_PLATFORM, required = false) final String platformHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_NETWORK_MODE, required = false) final String networkModeHeader,
            @RequestHeader(value = LocaflixHeaders.HEADER_USER_ID, required = false) final Long headerUserId,
            @AuthenticationPrincipal final LocaflixUserPrincipal principal) {
        final ClientPlatform platform = ClientPlatform.fromHeader(platformHeader);
        final boolean isLan = LocaflixHeaders.isLanNetworkMode(networkModeHeader);
        final Long resolvedUserId = principal != null ? principal.userId() : headerUserId;
        return ResponseEntity.ok(catalogService.getSeriesDetail(id, resolvedUserId, platform, isLan));
    }
}
