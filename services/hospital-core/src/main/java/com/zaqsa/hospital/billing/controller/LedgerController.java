package com.zaqsa.hospital.billing.controller;

import com.zaqsa.hospital.billing.dto.LedgerEntry;
import com.zaqsa.hospital.billing.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/billing/ledger")
@RequiredArgsConstructor
public class LedgerController {

    private final PaymentService paymentService;

    @GetMapping
    public ResponseEntity<List<LedgerEntry>> getLedger(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ResponseEntity.ok(paymentService.getLedger(from, to));
    }
}
