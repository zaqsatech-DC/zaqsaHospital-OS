package com.zaqsa.hospital.lab.controller;

import com.zaqsa.hospital.lab.dto.AcknowledgeCriticalRequest;
import com.zaqsa.hospital.lab.dto.CriticalResultDto;
import com.zaqsa.hospital.lab.service.CriticalResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/lab")
@RequiredArgsConstructor
@Tag(name = "Critical Results", description = "Pending critical lab results and clinician acknowledgement")
public class CriticalController {

    private final CriticalResultService criticalResultService;

    @GetMapping("/critical-pending")
    @Operation(summary = "List all unacknowledged critical lab results for the tenant")
    public ResponseEntity<List<CriticalResultDto>> getPendingCritical() {
        return ResponseEntity.ok(criticalResultService.getPendingCriticalResults());
    }

    @PutMapping("/results/{id}/acknowledge-critical")
    @Operation(summary = "Acknowledge a critical lab result by an authorized clinician")
    public ResponseEntity<CriticalResultDto> acknowledgeCritical(
            @PathVariable Long id,
            @Valid @RequestBody AcknowledgeCriticalRequest request
    ) {
        return ResponseEntity.ok(criticalResultService.acknowledgeCritical(id, request));
    }
}
