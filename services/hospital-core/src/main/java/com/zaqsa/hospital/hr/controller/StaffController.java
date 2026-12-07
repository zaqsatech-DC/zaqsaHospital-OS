package com.zaqsa.hospital.hr.controller;

import com.zaqsa.hospital.hr.dto.CredentialVerificationDto;
import com.zaqsa.hospital.hr.dto.OnboardStaffRequest;
import com.zaqsa.hospital.hr.dto.StaffProfileDto;
import com.zaqsa.hospital.hr.service.StaffService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/v1/hr/staff", "/hr/staff"})
@RequiredArgsConstructor
@Tag(name = "Staff Management", description = "Staff onboarding, credential verification, and offboarding")
public class StaffController {

    private final StaffService staffService;

    @PostMapping
    @Operation(summary = "Onboard a new staff member")
    public ResponseEntity<StaffProfileDto> onboard(@Valid @RequestBody OnboardStaffRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(staffService.onboard(request));
    }

    @GetMapping
    @Operation(summary = "List staff profiles for the current tenant")
    public ResponseEntity<List<StaffProfileDto>> listStaff(
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        return ResponseEntity.ok(staffService.listStaff(activeOnly));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get staff profile by ID")
    public ResponseEntity<StaffProfileDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(staffService.getStaffById(id));
    }

    @PostMapping("/{id}/verify-credentials")
    @Operation(summary = "Verify medical council registration and qualification credentials")
    public ResponseEntity<CredentialVerificationDto> verifyCredentials(@PathVariable Long id) {
        return ResponseEntity.ok(staffService.verifyCredentials(id));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate and revoke access for departed staff")
    public ResponseEntity<StaffProfileDto> deactivate(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate exitDate) {
        return ResponseEntity.ok(staffService.deactivateStaff(id, exitDate));
    }
}
