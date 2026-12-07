package com.zaqsa.hospital.lab.controller;

import com.zaqsa.hospital.lab.dto.ApproveResultRequest;
import com.zaqsa.hospital.lab.dto.EnterResultRequest;
import com.zaqsa.hospital.lab.dto.LabResultDto;
import com.zaqsa.hospital.lab.dto.VerifyResultRequest;
import com.zaqsa.hospital.lab.service.ResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/lab")
@RequiredArgsConstructor
@Tag(name = "Lab Results", description = "Enter, verify, approve, and release laboratory results")
public class ResultController {

    private final ResultService resultService;

    @PostMapping("/orders/{id}/results")
    @Operation(summary = "Enter or amend lab results for an order")
    public ResponseEntity<List<LabResultDto>> enterResults(
            @PathVariable Long id,
            @Valid @RequestBody EnterResultRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(resultService.enterResult(id, request));
    }

    @PutMapping("/results/{id}/verify")
    @Operation(summary = "Verify a lab result (technician)")
    public ResponseEntity<LabResultDto> verifyResult(
            @PathVariable Long id,
            @Valid @RequestBody VerifyResultRequest request
    ) {
        return ResponseEntity.ok(resultService.verifyResult(id, request));
    }

    @PutMapping("/results/{id}/approve")
    @Operation(summary = "Approve a lab result (pathologist)")
    public ResponseEntity<LabResultDto> approveResult(
            @PathVariable Long id,
            @Valid @RequestBody ApproveResultRequest request
    ) {
        return ResponseEntity.ok(resultService.approveResult(id, request));
    }

    @PutMapping("/results/{id}/release")
    @Operation(summary = "Release an approved lab result and publish lab.result.released event")
    public ResponseEntity<LabResultDto> releaseResult(
            @PathVariable Long id,
            @RequestParam(required = false) Long releasedBy
    ) {
        return ResponseEntity.ok(resultService.releaseResult(id, releasedBy));
    }
}
