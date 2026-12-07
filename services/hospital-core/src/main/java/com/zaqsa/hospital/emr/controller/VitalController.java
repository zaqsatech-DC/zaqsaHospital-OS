package com.zaqsa.hospital.emr.controller;

import com.zaqsa.hospital.emr.dto.VitalDto;
import com.zaqsa.hospital.emr.service.VitalService;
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
@RequestMapping("/emr/vitals")
@RequiredArgsConstructor
@Tag(name = "Vitals", description = "Patient vital signs recording and critical alert detection")
public class VitalController {

    private final VitalService vitalService;

    @PostMapping
    @Operation(summary = "Record patient vitals (publishes clinical.critical.alert if thresholds breached)")
    public ResponseEntity<VitalDto> recordVitals(@Valid @RequestBody VitalDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vitalService.recordVitals(request));
    }

    @GetMapping("/encounter/{encounterId}")
    @Operation(summary = "Get vitals recorded for an encounter")
    public ResponseEntity<List<VitalDto>> getByEncounter(@PathVariable UUID encounterId) {
        return ResponseEntity.ok(vitalService.getByEncounter(encounterId));
    }
}
