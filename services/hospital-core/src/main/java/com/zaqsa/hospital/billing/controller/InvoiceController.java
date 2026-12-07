package com.zaqsa.hospital.billing.controller;

import com.zaqsa.hospital.billing.dto.GenerateInvoiceRequest;
import com.zaqsa.hospital.billing.dto.InvoiceDto;
import com.zaqsa.hospital.billing.service.InvoiceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/billing/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @PostMapping
    public ResponseEntity<InvoiceDto> generateInvoice(@Valid @RequestBody GenerateInvoiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(invoiceService.generateInvoice(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceDto> getInvoice(@PathVariable UUID id) {
        return ResponseEntity.ok(invoiceService.getInvoice(id));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<InvoiceDto> cancelInvoice(
            @PathVariable UUID id,
            @RequestParam(required = false, defaultValue = "Cancelled by user") String reason) {
        return ResponseEntity.ok(invoiceService.cancelInvoice(id, reason));
    }

    @PutMapping("/{id}/financial-close")
    public ResponseEntity<InvoiceDto> closeFinancially(@PathVariable UUID id) {
        return ResponseEntity.ok(invoiceService.closeFinancially(id));
    }
}
