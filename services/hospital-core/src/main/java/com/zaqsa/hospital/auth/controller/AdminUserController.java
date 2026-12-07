package com.zaqsa.hospital.auth.controller;

import com.zaqsa.hospital.auth.dto.*;
import com.zaqsa.hospital.auth.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

/**
 * User administration — list, update, assign roles, deactivate.
 * Registration (POST /register) is on AuthController and open to any authenticated ADMIN caller.
 */
@RestController
@RequestMapping("/auth/admin/users")
@RequiredArgsConstructor
@Tag(name = "User Administration", description = "Manage hospital users, roles, and status")
public class AdminUserController {

    private final OrgService orgService;
    private final AuthService authService;

    @GetMapping
    @Operation(summary = "Paginated list of users for a tenant")
    public ResponseEntity<Page<UserDto>> listUsers(
            @RequestParam Long tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "fullName") String sort) {
        Page<UserDto> result = orgService
                .listUsers(tenantId, PageRequest.of(page, size, Sort.by(sort)))
                .map(authService::toUserDto);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single user")
    public ResponseEntity<UserDto> getUser(
            @PathVariable Long id,
            @RequestParam Long tenantId) {
        return ResponseEntity.ok(authService.toUserDto(orgService.getUser(id, tenantId)));
    }

    @PostMapping
    @Operation(summary = "Create a new user (alias for /register with admin context)")
    public ResponseEntity<UserDto> createUser(@Valid @RequestBody RegisterUserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user profile fields (fullName, email, phone, branchId, status…)")
    public ResponseEntity<UserDto> updateUser(
            @PathVariable Long id,
            @RequestParam Long tenantId,
            @RequestBody UpdateUserRequest req) {
        return ResponseEntity.ok(orgService.updateUser(id, tenantId, req, authService));
    }

    @PutMapping("/{id}/roles")
    @Operation(summary = "Replace a user's role set")
    public ResponseEntity<UserDto> assignRoles(
            @PathVariable Long id,
            @RequestParam Long tenantId,
            @RequestBody Map<String, Set<String>> body) {
        Set<String> roleSlugs = body.get("roleSlugs");
        if (roleSlugs == null || roleSlugs.isEmpty()) {
            throw new IllegalArgumentException("roleSlugs must be a non-empty set of role slug strings");
        }
        return ResponseEntity.ok(orgService.assignRoles(id, tenantId, roleSlugs, authService));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete (deactivate) a user")
    public ResponseEntity<Map<String, String>> deleteUser(
            @PathVariable Long id,
            @RequestParam Long tenantId) {
        orgService.softDeleteUser(id, tenantId);
        return ResponseEntity.ok(Map.of("message", "User deactivated successfully"));
    }
}
