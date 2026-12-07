package com.zaqsa.hospital.ipd.controller;

import com.zaqsa.hospital.ipd.dto.SurgeryChecklistRequest;
import com.zaqsa.hospital.ipd.dto.SurgeryRequest;
import com.zaqsa.hospital.ipd.dto.SurgeryScheduleDto;
import com.zaqsa.hospital.ipd.dto.SurgeryStatusRequest;
import com.zaqsa.hospital.ipd.entity.OperationTheatre;
import com.zaqsa.hospital.ipd.service.SurgeryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Operation Theatre & Surgeries", description = "OT scheduling, conflict prevention, and WHO surgical safety checklist")
public class SurgeryController {

    private final SurgeryService surgeryService;

    @GetMapping("/ipd/theatres")
    @Operation(summary = "List active operation theatres for current tenant")
    public ResponseEntity<List<OperationTheatre>> listTheatres() {
        return ResponseEntity.ok(surgeryService.listTheatres());
    }

    @PostMapping("/ipd/theatres")
    @Operation(summary = "Create an operation theatre")
    public ResponseEntity<OperationTheatre> createTheatre(@RequestBody OperationTheatre request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(surgeryService.createTheatre(request));
    }

    @PostMapping("/ipd/surgeries")
    @Operation(summary = "Schedule a surgery in an operation theatre (prevents overlapping slot conflicts)")
    public ResponseEntity<SurgeryScheduleDto> scheduleSurgery(@Valid @RequestBody SurgeryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(surgeryService.scheduleSurgery(request));
    }

    @PutMapping("/ipd/surgeries/{id}/checklist")
    @Operation(summary = "Record WHO surgical safety checklist verification")
    public ResponseEntity<SurgeryScheduleDto> recordChecklist(
            @PathVariable UUID id,
            @Valid @RequestBody SurgeryChecklistRequest request) {
        return ResponseEntity.ok(surgeryService.recordChecklist(id, request));
    }

    @PutMapping("/ipd/surgeries/{id}/status")
    @Operation(summary = "Update surgery status (requires completed safety checklist before IN_PROGRESS)")
    public ResponseEntity<SurgeryScheduleDto> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody SurgeryStatusRequest request) {
        return ResponseEntity.ok(surgeryService.updateStatus(id, request));
    }
}
