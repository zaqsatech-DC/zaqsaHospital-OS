package com.zaqsa.hospital.emr.controller;

import com.zaqsa.hospital.emr.dto.MedicationOrderDto;
import com.zaqsa.hospital.emr.service.MedicationOrderService;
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
@RequestMapping("/emr/medication-orders")
@RequiredArgsConstructor
@Tag(name = "Medication Orders", description = "CPOE medication ordering, hold, and discontinue")
public class MedicationOrderController {

    private final MedicationOrderService orderService;

    @PostMapping
    @Operation(summary = "Create a new medication order")
    public ResponseEntity<MedicationOrderDto> createOrder(@Valid @RequestBody MedicationOrderDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(request));
    }

    @PutMapping("/{id}/hold")
    @Operation(summary = "Place an active medication order on hold")
    public ResponseEntity<MedicationOrderDto> holdOrder(
            @PathVariable UUID id,
            @RequestParam UUID heldBy,
            @RequestParam(required = false, defaultValue = "Clinical hold") String reason) {
        return ResponseEntity.ok(orderService.holdOrder(id, heldBy, reason));
    }

    @PutMapping("/{id}/discontinue")
    @Operation(summary = "Discontinue a medication order")
    public ResponseEntity<MedicationOrderDto> discontinueOrder(
            @PathVariable UUID id,
            @RequestParam UUID discontinuedBy,
            @RequestParam(required = false, defaultValue = "Discontinued by physician") String reason) {
        return ResponseEntity.ok(orderService.discontinueOrder(id, discontinuedBy, reason));
    }

    @GetMapping("/encounter/{encounterId}")
    @Operation(summary = "List medication orders for an encounter")
    public ResponseEntity<List<MedicationOrderDto>> getByEncounter(@PathVariable UUID encounterId) {
        return ResponseEntity.ok(orderService.getByEncounter(encounterId));
    }
}
