package com.zaqsa.hospital.billing.controller;

import com.zaqsa.hospital.billing.dto.PaymentDto;
import com.zaqsa.hospital.billing.dto.PaymentRequest;
import com.zaqsa.hospital.billing.dto.RefundRequest;
import com.zaqsa.hospital.billing.service.PaymentService;
import com.zaqsa.hospital.billing.service.RefundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/billing/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final RefundService refundService;

    @PostMapping
    public ResponseEntity<PaymentDto> collectPayment(@Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.collectPayment(request));
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<PaymentDto> refundPayment(
            @PathVariable UUID id,
            @Valid @RequestBody RefundRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(refundService.processRefund(id, request));
    }
}
