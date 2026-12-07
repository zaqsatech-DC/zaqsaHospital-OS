package com.zaqsa.hospital.auth.controller;

import com.zaqsa.hospital.auth.dto.SuperAdminDtos.*;
import com.zaqsa.hospital.auth.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/auth/superadmin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "ZAQSA Super Admin", description = "Cross-hospital tenant management, subscriptions, feature toggles and global roles")
public class SuperAdminController {

    private final SubscriptionService subscriptionService;

    @GetMapping("/roles")
    @Operation(summary = "Canonical ZAQSA 13-role platform governance structure")
    public ResponseEntity<List<RoleStructureDto>> getRoleStructure() {
        return ResponseEntity.ok(subscriptionService.getRoleStructure());
    }

    @GetMapping("/features")
    @Operation(summary = "All configurable ZAQSA hospital features across subscription tiers")
    public ResponseEntity<List<FeatureInfoDto>> getFeatureCatalog() {
        return ResponseEntity.ok(subscriptionService.getFeatureCatalog());
    }

    @GetMapping("/tenants")
    @Operation(summary = "List all hospital tenants, subscriptions, and enabled features")
    public ResponseEntity<List<TenantSummaryDto>> listTenants() {
        return ResponseEntity.ok(subscriptionService.listAllTenants());
    }

    @GetMapping("/tenants/{id}")
    @Operation(summary = "Get a hospital tenant with subscription and feature matrix")
    public ResponseEntity<TenantSummaryDto> getTenant(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.getTenantSummary(id));
    }

    @PostMapping("/tenants")
    @Operation(summary = "Onboard a new hospital tenant with subscription, features, roles, starter branch, and admin")
    public ResponseEntity<TenantSummaryDto> createTenant(
            @Valid @RequestBody CreateTenantRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(subscriptionService.createTenant(request, actor));
    }

    @PutMapping("/tenants/{id}/subscription")
    @Operation(summary = "Update a hospital's subscription plan, billing limits, status, and features")
    public ResponseEntity<TenantSummaryDto> updateSubscription(
            @PathVariable Long id,
            @RequestBody UpdateSubscriptionRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        return ResponseEntity.ok(subscriptionService.updateSubscription(id, request, actor));
    }

    @PutMapping("/tenants/{id}/features")
    @Operation(summary = "Enable or disable specific features for a hospital tenant")
    public ResponseEntity<TenantSummaryDto> updateFeatures(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> features,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        return ResponseEntity.ok(subscriptionService.updateFeatures(id, features, actor));
    }

    @PutMapping("/tenants/{id}/status")
    @Operation(summary = "Activate or suspend a hospital tenant")
    public ResponseEntity<TenantSummaryDto> updateTenantStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        String status = body.getOrDefault("status", "ACTIVE");
        return ResponseEntity.ok(subscriptionService.updateTenantStatus(id, status, actor));
    }
}
