package com.zaqsa.hospital.ipd.controller;

import com.zaqsa.hospital.ipd.dto.AdmissionDto;
import com.zaqsa.hospital.ipd.dto.AdmissionRequest;
import com.zaqsa.hospital.ipd.dto.DischargeRequest;
import com.zaqsa.hospital.ipd.dto.TransferBedRequest;
import com.zaqsa.hospital.ipd.service.AdmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/ipd/admissions")
@RequiredArgsConstructor
@Tag(name = "IPD Admissions", description = "Patient admission, bed transfer, and discharge lifecycle")
public class AdmissionController {

    private final AdmissionService admissionService;

    @PostMapping
    @Operation(summary = "Admit a patient to an available or reserved bed")
    public ResponseEntity<AdmissionDto> admitPatient(@Valid @RequestBody AdmissionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(admissionService.admitPatient(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get admission details by ID")
    public ResponseEntity<AdmissionDto> getAdmission(@PathVariable UUID id) {
        return ResponseEntity.ok(admissionService.getAdmission(id));
    }

    @PutMapping("/{id}/transfer")
    @Operation(summary = "Transfer an admitted patient to another bed")
    public ResponseEntity<AdmissionDto> transferBed(
            @PathVariable UUID id,
            @Valid @RequestBody TransferBedRequest request) {
        return ResponseEntity.ok(admissionService.transferBed(id, request));
    }

    @PutMapping("/{id}/discharge")
    @Operation(summary = "Discharge (or mark expired) an admitted patient and trigger housekeeping")
    public ResponseEntity<AdmissionDto> dischargePatient(
            @PathVariable UUID id,
            @Valid @RequestBody DischargeRequest request) {
        return ResponseEntity.ok(admissionService.dischargePatient(id, request));
    }
}
