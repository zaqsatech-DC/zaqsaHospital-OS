package com.zaqsa.hospital.radiology.controller;

import com.zaqsa.hospital.radiology.dto.OrderScanRequest;
import com.zaqsa.hospital.radiology.dto.RadiologyOrderDto;
import com.zaqsa.hospital.radiology.dto.SafetyCheckRequest;
import com.zaqsa.hospital.radiology.dto.ScheduleScanRequest;
import com.zaqsa.hospital.radiology.entity.RadiologyOrderStatus;
import com.zaqsa.hospital.radiology.service.RadiologyOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/radiology/orders", "/radiology/orders"})
@RequiredArgsConstructor
@Tag(name = "Radiology Orders", description = "RIS order lifecycle: order, schedule, safety check, image acquisition")
public class RadiologyOrderController {

    private final RadiologyOrderService orderService;

    @PostMapping
    @Operation(summary = "Create a new radiology scan order")
    public ResponseEntity<RadiologyOrderDto> orderScan(@Valid @RequestBody OrderScanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.orderScan(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get radiology order by ID")
    public ResponseEntity<RadiologyOrderDto> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrder(id));
    }

    @GetMapping("/encounter/{encounterId}")
    @Operation(summary = "List radiology orders for an encounter")
    public ResponseEntity<List<RadiologyOrderDto>> getByEncounter(@PathVariable Long encounterId) {
        return ResponseEntity.ok(orderService.getOrdersByEncounter(encounterId));
    }

    @GetMapping("/patient/{patientId}")
    @Operation(summary = "List radiology orders for a patient")
    public ResponseEntity<List<RadiologyOrderDto>> getByPatient(@PathVariable Long patientId) {
        return ResponseEntity.ok(orderService.getOrdersByPatient(patientId));
    }

    @GetMapping
    @Operation(summary = "List radiology orders by status")
    public ResponseEntity<List<RadiologyOrderDto>> getByStatus(
            @RequestParam(defaultValue = "ORDERED") RadiologyOrderStatus status) {
        return ResponseEntity.ok(orderService.getOrdersByStatus(status));
    }

    @PutMapping("/{id}/schedule")
    @Operation(summary = "Schedule a radiology scan")
    public ResponseEntity<RadiologyOrderDto> scheduleScan(
            @PathVariable Long id,
            @Valid @RequestBody ScheduleScanRequest request) {
        return ResponseEntity.ok(orderService.scheduleScan(id, request));
    }

    @PutMapping("/{id}/safety-check")
    @Operation(summary = "Perform pre-scan safety / contraindication check")
    public ResponseEntity<RadiologyOrderDto> safetyCheck(
            @PathVariable Long id,
            @Valid @RequestBody SafetyCheckRequest request) {
        return ResponseEntity.ok(orderService.safetyCheck(id, request));
    }

    @PutMapping("/{id}/acquire")
    @Operation(summary = "Record image acquisition and generate accession number")
    public ResponseEntity<RadiologyOrderDto> acquireImages(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.acquireImages(id));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel a radiology order")
    public ResponseEntity<RadiologyOrderDto> cancelOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }
}
