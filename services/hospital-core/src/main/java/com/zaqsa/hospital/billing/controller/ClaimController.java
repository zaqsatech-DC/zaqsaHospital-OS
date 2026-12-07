package com.zaqsa.hospital.billing.controller;

import com.zaqsa.hospital.billing.dto.ClaimDto;
import com.zaqsa.hospital.billing.dto.SubmitClaimRequest;
import com.zaqsa.hospital.billing.entity.ClaimStatus;
import com.zaqsa.hospital.billing.service.InsuranceClaimService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/billing/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final InsuranceClaimService claimService;

    @PostMapping
    public ResponseEntity<ClaimDto> submitClaim(@Valid @RequestBody SubmitClaimRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(claimService.submitClaim(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClaimDto> getClaim(@PathVariable UUID id) {
        return ResponseEntity.ok(claimService.getClaim(id));
    }

    @GetMapping
    public ResponseEntity<List<ClaimDto>> getClaimsByStatus(
            @RequestParam(defaultValue = "SUBMITTED") ClaimStatus status) {
        return ResponseEntity.ok(claimService.getClaimsByStatus(status));
    }

    @PutMapping("/{id}/reconcile")
    public ResponseEntity<ClaimDto> reconcileClaim(
            @PathVariable UUID id,
            @RequestParam(required = false) BigDecimal approvedAmount,
            @RequestParam(required = false) BigDecimal settledAmount,
            @RequestParam(required = false) String rejectionReason) {
        return ResponseEntity.ok(claimService.reconcileClaim(id, approvedAmount, settledAmount, rejectionReason));
    }

    @GetMapping("/verify-policy")
    public ResponseEntity<Map<String, Boolean>> verifyPolicy(
            @RequestParam UUID payerId,
            @RequestParam String policyNumber) {
        boolean valid = claimService.verifyPolicy(payerId, policyNumber);
        return ResponseEntity.ok(Map.of("verified", valid));
    }
}
