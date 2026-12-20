package com.locaflix.server.controller;

import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.PublicInviteInfoDto;
import com.locaflix.server.dto.SignupWithInviteRequest;
import com.locaflix.server.service.InviteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class InviteSignupController {

    private final InviteService inviteService;

    @GetMapping("/invites/{token}")
    public ResponseEntity<PublicInviteInfoDto> inspectInvite(
            @PathVariable("token") final String token) {
        return ResponseEntity.ok(inviteService.inspectInvite(token));
    }

    @PostMapping("/signup-with-invite")
    public ResponseEntity<AuthTokenResponse> signupWithInvite(
            @Valid @RequestBody final SignupWithInviteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inviteService.signupWithInvite(request));
    }
}
