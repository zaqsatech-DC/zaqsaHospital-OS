package com.zaqsa.hospital.emr.controller;

import com.zaqsa.hospital.emr.dto.AdministrationDto;
import com.zaqsa.hospital.emr.service.MedicationAdministrationService;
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
@RequestMapping("/emr/medication-administrations")
@RequiredArgsConstructor
@Tag(name = "Medication Administrations", description = "MAR recording and missed dose escalation")
public class MedicationAdministrationController {

    private final MedicationAdministrationService administrationService;

    @PostMapping
    @Operation(summary = "Record a medication administration (missed doses trigger RabbitMQ escalation)")
    public ResponseEntity<AdministrationDto> recordAdministration(@Valid @RequestBody AdministrationDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(administrationService.recordAdministration(request));
    }

    @GetMapping("/order/{orderId}")
    @Operation(summary = "Get administration history for a medication order")
    public ResponseEntity<List<AdministrationDto>> getByOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(administrationService.getByOrder(orderId));
    }
}
