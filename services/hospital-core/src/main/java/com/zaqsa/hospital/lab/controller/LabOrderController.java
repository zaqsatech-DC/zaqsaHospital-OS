package com.zaqsa.hospital.lab.controller;

import com.zaqsa.hospital.lab.dto.CollectSampleRequest;
import com.zaqsa.hospital.lab.dto.LabOrderDto;
import com.zaqsa.hospital.lab.dto.OrderTestRequest;
import com.zaqsa.hospital.lab.dto.WorklistItemDto;
import com.zaqsa.hospital.lab.service.LabOrderService;
import com.zaqsa.hospital.lab.service.WorklistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/lab")
@RequiredArgsConstructor
@Tag(name = "Lab Orders & Worklist", description = "Laboratory order management, sample collection, and worklist")
public class LabOrderController {

    private final LabOrderService labOrderService;
    private final WorklistService worklistService;

    @PostMapping("/orders")
    @Operation(summary = "Create a new lab test order")
    public ResponseEntity<LabOrderDto> createOrder(@Valid @RequestBody OrderTestRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(labOrderService.order(request));
    }

    @GetMapping("/orders/{id}")
    @Operation(summary = "Get lab order by ID")
    public ResponseEntity<LabOrderDto> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(labOrderService.getOrder(id));
    }

    @GetMapping("/orders/barcode/{barcode}")
    @Operation(summary = "Get lab order by specimen barcode")
    public ResponseEntity<LabOrderDto> getOrderByBarcode(@PathVariable String barcode) {
        return ResponseEntity.ok(labOrderService.getOrderByBarcode(barcode));
    }

    @PutMapping("/orders/{id}/collect")
    @Operation(summary = "Record sample collection and auto-generate barcode if omitted")
    public ResponseEntity<LabOrderDto> collectSample(
            @PathVariable Long id,
            @Valid @RequestBody CollectSampleRequest request
    ) {
        return ResponseEntity.ok(labOrderService.collectSample(id, request));
    }

    @PutMapping("/orders/{id}/cancel")
    @Operation(summary = "Cancel a lab order")
    public ResponseEntity<LabOrderDto> cancelOrder(
            @PathVariable Long id,
            @RequestParam(required = false) Long cancelledBy,
            @RequestParam(required = false) String reason
    ) {
        return ResponseEntity.ok(labOrderService.cancel(id, cancelledBy, reason));
    }

    @GetMapping("/worklist")
    @Operation(summary = "Get pending lab worklist optionally filtered by lab section/department")
    public ResponseEntity<List<WorklistItemDto>> getWorklist(
            @RequestParam(required = false) String department
    ) {
        return ResponseEntity.ok(worklistService.getPendingWorklist(department));
    }
}
