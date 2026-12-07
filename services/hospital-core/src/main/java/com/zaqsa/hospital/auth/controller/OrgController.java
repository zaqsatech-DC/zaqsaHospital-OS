package com.zaqsa.hospital.auth.controller;

import com.zaqsa.hospital.auth.dto.*;
import com.zaqsa.hospital.auth.entity.*;
import com.zaqsa.hospital.auth.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Organisation management — branches, departments, roles.
 * Protected at the gateway by RBAC; all endpoints require an authenticated JWT.
 * Tenant isolation: tenantId is always taken from request body / path, and callers
 * are expected to supply their own tenantId (the gateway could enforce this further
 * via the x-tenant-id header in a later hardening pass).
 */
@RestController
@RequestMapping("/auth/admin")
@RequiredArgsConstructor
@Tag(name = "Organisation Management", description = "CRUD for branches, departments, and roles")
public class OrgController {

    private final OrgService orgService;

    // ── Branches ──────────────────────────────────────────────────────────────

    @GetMapping("/branches")
    @Operation(summary = "List all branches for a tenant")
    public ResponseEntity<List<Branch>> listBranches(@RequestParam Long tenantId) {
        return ResponseEntity.ok(orgService.listBranches(tenantId));
    }

    @GetMapping("/branches/{id}")
    @Operation(summary = "Get a single branch")
    public ResponseEntity<Branch> getBranch(@PathVariable Long id, @RequestParam Long tenantId) {
        return ResponseEntity.ok(orgService.getBranch(id, tenantId));
    }

    @PostMapping("/branches")
    @Operation(summary = "Create a new branch")
    public ResponseEntity<Branch> createBranch(@Valid @RequestBody BranchRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orgService.createBranch(req));
    }

    @PutMapping("/branches/{id}")
    @Operation(summary = "Update branch details")
    public ResponseEntity<Branch> updateBranch(
            @PathVariable Long id,
            @RequestParam Long tenantId,
            @RequestBody BranchRequest req) {
        return ResponseEntity.ok(orgService.updateBranch(id, tenantId, req));
    }

    // ── Departments ───────────────────────────────────────────────────────────

    @GetMapping("/departments")
    @Operation(summary = "List all departments for a branch")
    public ResponseEntity<List<Department>> listDepartments(@RequestParam Long branchId) {
        return ResponseEntity.ok(orgService.listDepartments(branchId));
    }

    @GetMapping("/departments/{id}")
    @Operation(summary = "Get a single department")
    public ResponseEntity<Department> getDepartment(@PathVariable Long id, @RequestParam Long branchId) {
        return ResponseEntity.ok(orgService.getDepartment(id, branchId));
    }

    @PostMapping("/departments")
    @Operation(summary = "Create a new department")
    public ResponseEntity<Department> createDepartment(@Valid @RequestBody DepartmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orgService.createDepartment(req));
    }

    @PutMapping("/departments/{id}")
    @Operation(summary = "Update department details")
    public ResponseEntity<Department> updateDepartment(
            @PathVariable Long id,
            @RequestParam Long branchId,
            @RequestBody DepartmentRequest req) {
        return ResponseEntity.ok(orgService.updateDepartment(id, branchId, req));
    }

    // ── Roles ─────────────────────────────────────────────────────────────────

    @GetMapping("/roles")
    @Operation(summary = "List all roles for a tenant")
    public ResponseEntity<List<Role>> listRoles(@RequestParam Long tenantId) {
        return ResponseEntity.ok(orgService.listRoles(tenantId));
    }

    @GetMapping("/roles/{id}")
    @Operation(summary = "Get a single role")
    public ResponseEntity<Role> getRole(@PathVariable Long id, @RequestParam Long tenantId) {
        return ResponseEntity.ok(orgService.getRole(id, tenantId));
    }

    @PostMapping("/roles")
    @Operation(summary = "Create a custom role")
    public ResponseEntity<Role> createRole(@Valid @RequestBody RoleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orgService.createRole(req));
    }

    @PutMapping("/roles/{id}")
    @Operation(summary = "Update a custom role")
    public ResponseEntity<Role> updateRole(
            @PathVariable Long id,
            @RequestParam Long tenantId,
            @RequestBody RoleRequest req) {
        return ResponseEntity.ok(orgService.updateRole(id, tenantId, req));
    }

    @GetMapping("/staff-profiles")
    @Operation(summary = "List public-safe staff/doctor profile attributes for a tenant")
    public ResponseEntity<List<Map<String, Object>>> listStaffProfiles(@RequestParam Long tenantId) {
        return ResponseEntity.ok(orgService.listStaffProfilesForTenant(tenantId));
    }

    // ── Queue Mode & OPD Settings ─────────────────────────────────────────────

    @GetMapping("/queue-settings")
    @Operation(summary = "Get tenant queue_mode and opening-window settings")
    public ResponseEntity<SuperAdminDtos.QueueSettingsDto> getQueueSettings(
            @RequestParam(required = false) Long tenantId,
            @RequestHeader(value = "X-Tenant-Id", required = false) Long headerTenantId) {
        Long resolvedTenantId = tenantId != null ? tenantId : headerTenantId;
        if (resolvedTenantId == null) {
            throw new IllegalArgumentException("tenantId is required");
        }
        return ResponseEntity.ok(orgService.getQueueSettings(resolvedTenantId));
    }

    @PutMapping("/queue-settings")
    @Operation(summary = "Update tenant queue_mode and opening-window settings")
    public ResponseEntity<SuperAdminDtos.QueueSettingsDto> updateQueueSettings(
            @RequestParam(required = false) Long tenantId,
            @RequestHeader(value = "X-Tenant-Id", required = false) Long headerTenantId,
            @RequestBody SuperAdminDtos.QueueSettingsDto req) {
        Long resolvedTenantId = tenantId != null ? tenantId : headerTenantId;
        if (resolvedTenantId == null) {
            throw new IllegalArgumentException("tenantId is required");
        }
        return ResponseEntity.ok(orgService.updateQueueSettings(resolvedTenantId, req));
    }
}
