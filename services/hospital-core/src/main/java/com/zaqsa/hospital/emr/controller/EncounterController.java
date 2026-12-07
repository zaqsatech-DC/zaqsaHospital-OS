package com.zaqsa.hospital.emr.controller;

import com.zaqsa.hospital.emr.dto.CreateEncounterRequest;
import com.zaqsa.hospital.emr.dto.EncounterDto;
import com.zaqsa.hospital.emr.service.EncounterService;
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
@RequestMapping("/emr/encounters")
@RequiredArgsConstructor
@Tag(name = "Encounters", description = "Clinical encounter lifecycle management")
public class EncounterController {

    private final EncounterService encounterService;

    @PostMapping
    @Operation(summary = "Open a new clinical encounter (emergency encounters allowed without patientId)")
    public ResponseEntity<EncounterDto> openEncounter(@Valid @RequestBody CreateEncounterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(encounterService.openEncounter(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get encounter by ID")
    public ResponseEntity<EncounterDto> getEncounter(@PathVariable UUID id) {
        return ResponseEntity.ok(encounterService.getById(id));
    }

    @GetMapping("/patient/{patientId}")
    @Operation(summary = "List encounters for a patient")
    public ResponseEntity<List<EncounterDto>> getPatientEncounters(@PathVariable UUID patientId) {
        return ResponseEntity.ok(encounterService.getByPatient(patientId));
    }

    @PutMapping("/{id}/close")
    @Operation(summary = "Close an open encounter")
    public ResponseEntity<EncounterDto> closeEncounter(
            @PathVariable UUID id,
            @RequestParam UUID closedBy) {
        return ResponseEntity.ok(encounterService.closeEncounter(id, closedBy));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel an encounter")
    public ResponseEntity<EncounterDto> cancelEncounter(
            @PathVariable UUID id,
            @RequestParam UUID cancelledBy,
            @RequestParam(required = false, defaultValue = "Cancelled by clinician") String reason) {
        return ResponseEntity.ok(encounterService.cancelEncounter(id, cancelledBy, reason));
    }
}
