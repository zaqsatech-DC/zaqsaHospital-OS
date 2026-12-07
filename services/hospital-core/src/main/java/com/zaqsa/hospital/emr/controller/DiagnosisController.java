package com.zaqsa.hospital.emr.controller;

import com.zaqsa.hospital.emr.dto.DiagnosisDto;
import com.zaqsa.hospital.emr.service.DiagnosisService;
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
@RequestMapping("/emr/diagnoses")
@RequiredArgsConstructor
@Tag(name = "Diagnoses", description = "ICD-10 clinical diagnoses management")
public class DiagnosisController {

    private final DiagnosisService diagnosisService;

    @PostMapping
    @Operation(summary = "Add a diagnosis to an encounter")
    public ResponseEntity<DiagnosisDto> addDiagnosis(@Valid @RequestBody DiagnosisDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(diagnosisService.addDiagnosis(request));
    }

    @GetMapping("/encounter/{encounterId}")
    @Operation(summary = "Get diagnoses for an encounter")
    public ResponseEntity<List<DiagnosisDto>> getByEncounter(@PathVariable UUID encounterId) {
        return ResponseEntity.ok(diagnosisService.getByEncounter(encounterId));
    }

    @GetMapping("/patient/{patientId}")
    @Operation(summary = "Get diagnosis history for a patient")
    public ResponseEntity<List<DiagnosisDto>> getByPatient(@PathVariable UUID patientId) {
        return ResponseEntity.ok(diagnosisService.getByPatient(patientId));
    }
}
