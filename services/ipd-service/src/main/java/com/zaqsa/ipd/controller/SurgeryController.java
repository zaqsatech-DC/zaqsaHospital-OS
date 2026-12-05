package com.zaqsa.ipd.controller;

import com.zaqsa.ipd.dto.SurgeryChecklistRequest;
import com.zaqsa.ipd.dto.SurgeryRequest;
import com.zaqsa.ipd.dto.SurgeryScheduleDto;
import com.zaqsa.ipd.dto.SurgeryStatusRequest;
import com.zaqsa.ipd.service.SurgeryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/ipd/surgeries")
@RequiredArgsConstructor
@Tag(name = "Operation Theatre & Surgeries", description = "OT scheduling, conflict prevention, and WHO surgical safety checklist")
public class SurgeryController {

    private final SurgeryService surgeryService;

    @PostMapping
    @Operation(summary = "Schedule a surgery in an operation theatre (prevents overlapping slot conflicts)")
    public ResponseEntity<SurgeryScheduleDto> scheduleSurgery(@Valid @RequestBody SurgeryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(surgeryService.scheduleSurgery(request));
    }

    @PutMapping("/{id}/checklist")
    @Operation(summary = "Record WHO surgical safety checklist verification")
    public ResponseEntity<SurgeryScheduleDto> recordChecklist(
            @PathVariable UUID id,
            @Valid @RequestBody SurgeryChecklistRequest request) {
        return ResponseEntity.ok(surgeryService.recordChecklist(id, request));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Update surgery status (requires completed safety checklist before IN_PROGRESS)")
    public ResponseEntity<SurgeryScheduleDto> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody SurgeryStatusRequest request) {
        return ResponseEntity.ok(surgeryService.updateStatus(id, request));
    }
}
