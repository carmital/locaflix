package com.locaflix.server.controller;

import com.locaflix.server.dto.CreateInviteRequest;
import com.locaflix.server.dto.InviteDto;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.service.InviteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/invites")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminInviteController {

    private final InviteService inviteService;

    @PostMapping
    public ResponseEntity<InviteDto> createInvite(
            @AuthenticationPrincipal final LocaflixUserPrincipal principal,
            @Valid @RequestBody final CreateInviteRequest request,
            final HttpServletRequest httpRequest) {
        final String origin = httpRequest.getHeader(HttpHeaders.ORIGIN);
        final InviteDto created = inviteService.createInvite(principal.userId(), request, origin);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<InviteDto>> listInvites() {
        return ResponseEntity.ok(inviteService.listInvites());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revokeInvite(@PathVariable("id") final Long id) {
        inviteService.revokeInvite(id);
        return ResponseEntity.noContent().build();
    }
}
