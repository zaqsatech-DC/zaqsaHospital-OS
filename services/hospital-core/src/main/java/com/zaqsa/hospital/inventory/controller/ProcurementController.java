package com.zaqsa.hospital.inventory.controller;

import com.zaqsa.hospital.inventory.dto.*;
import com.zaqsa.hospital.inventory.service.ProcurementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/procurement", "/inventory/procurement"})
@RequiredArgsConstructor
@Tag(name = "Procurement", description = "Vendors, Purchase Requests, and Purchase Orders")
public class ProcurementController {

    private final ProcurementService procurementService;

    @PostMapping("/vendors")
    @Operation(summary = "Register a vendor")
    public ResponseEntity<VendorDto> createVendor(@Valid @RequestBody VendorDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(procurementService.createVendor(dto));
    }

    @GetMapping("/vendors")
    @Operation(summary = "List all vendors for current tenant")
    public ResponseEntity<List<VendorDto>> listVendors() {
        return ResponseEntity.ok(procurementService.listVendors());
    }

    @PostMapping("/vendors/{id}/approve")
    @Operation(summary = "Approve a vendor")
    public ResponseEntity<VendorDto> approveVendor(@PathVariable Long id) {
        return ResponseEntity.ok(procurementService.approveVendor(id));
    }

    @PostMapping("/purchase-requests")
    @Operation(summary = "Create a purchase request")
    public ResponseEntity<PurchaseRequestDto> createPurchaseRequest(@Valid @RequestBody PurchaseRequestCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(procurementService.createPurchaseRequest(dto));
    }

    @GetMapping("/purchase-requests")
    @Operation(summary = "List purchase requests")
    public ResponseEntity<List<PurchaseRequestDto>> listPurchaseRequests() {
        return ResponseEntity.ok(procurementService.listPurchaseRequests());
    }

    @PostMapping("/purchase-requests/{id}/approve")
    @Operation(summary = "Approve a purchase request (enforces segregation of duties)")
    public ResponseEntity<PurchaseRequestDto> approvePurchaseRequest(@PathVariable Long id,
                                                                     @RequestParam Long approverId) {
        return ResponseEntity.ok(procurementService.approvePurchaseRequest(id, approverId));
    }

    @PostMapping("/purchase-requests/{id}/reject")
    @Operation(summary = "Reject a purchase request")
    public ResponseEntity<PurchaseRequestDto> rejectPurchaseRequest(@PathVariable Long id,
                                                                    @RequestParam Long reviewerId) {
        return ResponseEntity.ok(procurementService.rejectPurchaseRequest(id, reviewerId));
    }

    @PostMapping("/purchase-orders")
    @Operation(summary = "Create a purchase order from an approved purchase request")
    public ResponseEntity<PurchaseOrderDto> createPurchaseOrder(@Valid @RequestBody PurchaseOrderCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(procurementService.createPurchaseOrder(dto));
    }

    @GetMapping("/purchase-orders")
    @Operation(summary = "List purchase orders")
    public ResponseEntity<List<PurchaseOrderDto>> listPurchaseOrders() {
        return ResponseEntity.ok(procurementService.listPurchaseOrders());
    }
}
