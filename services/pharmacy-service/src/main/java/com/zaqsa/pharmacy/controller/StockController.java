package com.zaqsa.pharmacy.controller;

import com.zaqsa.pharmacy.dto.AdjustStockRequest;
import com.zaqsa.pharmacy.dto.ReceiveStockRequest;
import com.zaqsa.pharmacy.dto.StockItemDto;
import com.zaqsa.pharmacy.dto.StockMovementDto;
import com.zaqsa.pharmacy.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/pharmacy/stock")
@RequiredArgsConstructor
@Tag(name = "Pharmacy Stock", description = "Stock inventory, receipt, adjustment, and audit movement endpoints")
public class StockController {

    private final StockService stockService;

    @GetMapping
    @Operation(summary = "List stock items (optionally filtered by locationId)")
    public ResponseEntity<Page<StockItemDto>> getStock(
            @RequestParam(required = false) Long locationId,
            Pageable pageable) {
        return ResponseEntity.ok(stockService.getStock(locationId, pageable));
    }

    @PostMapping("/receive")
    @Operation(summary = "Receive stock batch into a location and record PURCHASE_RECEIPT movement")
    public ResponseEntity<StockItemDto> receiveStock(@Valid @RequestBody ReceiveStockRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.receiveStock(request));
    }

    @PostMapping("/adjust")
    @Operation(summary = "Adjust stock quantity and record ADJUSTMENT/WASTAGE movement")
    public ResponseEntity<StockItemDto> adjustStock(@Valid @RequestBody AdjustStockRequest request) {
        return ResponseEntity.ok(stockService.adjustStock(request));
    }

    @PostMapping("/write-off-expired")
    @Operation(summary = "Write off all expired stock batches and record EXPIRY_WRITE_OFF movements")
    public ResponseEntity<List<StockMovementDto>> writeOffExpired(
            @RequestParam(required = false) Long performedBy) {
        return ResponseEntity.ok(stockService.writeOffExpired(performedBy));
    }

    @GetMapping("/movements")
    @Operation(summary = "List stock movement audit trail")
    public ResponseEntity<Page<StockMovementDto>> getMovements(
            @RequestParam(required = false) Long stockItemId,
            @RequestParam(required = false) Long locationId,
            Pageable pageable) {
        return ResponseEntity.ok(stockService.getMovements(stockItemId, locationId, pageable));
    }
}
