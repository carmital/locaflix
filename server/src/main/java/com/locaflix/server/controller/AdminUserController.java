package com.locaflix.server.controller;

import com.locaflix.server.dto.AdminUserDto;
import com.locaflix.server.dto.UpdateUserAccessRequest;
import com.locaflix.server.service.AdminUserService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public ResponseEntity<List<AdminUserDto>> listUsers() {
        return ResponseEntity.ok(adminUserService.listUsers());
    }

    @PutMapping("/{id}/access")
    public ResponseEntity<AdminUserDto> updateUserAccess(
            @PathVariable("id") final Long id,
            @Valid @RequestBody final UpdateUserAccessRequest request) {
        return ResponseEntity.ok(adminUserService.updateUserAccess(id, request));
    }

    @PostMapping("/{id}/suspend")
    public ResponseEntity<AdminUserDto> suspendUser(@PathVariable("id") final Long id) {
        return ResponseEntity.ok(adminUserService.suspendUser(id));
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<AdminUserDto> activateUser(@PathVariable("id") final Long id) {
        return ResponseEntity.ok(adminUserService.activateUser(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable("id") final Long id) {
        adminUserService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
