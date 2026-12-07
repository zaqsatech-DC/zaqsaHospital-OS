package com.zaqsa.hospital.pharmacy.controller;

import com.zaqsa.hospital.pharmacy.dto.*;
import com.zaqsa.hospital.pharmacy.service.DispenseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pharmacy")
@RequiredArgsConstructor
@Tag(name = "Pharmacy Dispense", description = "Medication order dispense queue, dispensing, and returns")
public class DispenseController {

    private final DispenseService dispenseService;

    @PostMapping("/dispense")
    @Operation(summary = "Dispense medication for an order, check batch expiry, update stock, and post billing charge")
    public ResponseEntity<DispenseResponse> dispense(@Valid @RequestBody DispenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(dispenseService.dispense(request));
    }

    @GetMapping("/dispense/queue")
    @Operation(summary = "Get pending medication orders in the dispense queue (STAT first)")
    public ResponseEntity<Page<DispenseQueueItemDto>> getDispenseQueue(Pageable pageable) {
        return ResponseEntity.ok(dispenseService.getDispenseQueue(pageable));
    }

    @PostMapping("/returns")
    @Operation(summary = "Return unused medication to pharmacy stock and record RETURN_FROM_WARD movement")
    public ResponseEntity<StockItemDto> processReturn(@Valid @RequestBody ReturnRequest request) {
        return ResponseEntity.ok(dispenseService.processReturn(request));
    }
}
