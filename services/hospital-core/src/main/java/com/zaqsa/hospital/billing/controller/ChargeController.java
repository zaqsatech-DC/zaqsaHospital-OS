package com.zaqsa.hospital.billing.controller;

import com.zaqsa.hospital.billing.dto.ChargeDto;
import com.zaqsa.hospital.billing.dto.PostChargeRequest;
import com.zaqsa.hospital.billing.service.ChargeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/billing/charges")
@RequiredArgsConstructor
public class ChargeController {

    private final ChargeService chargeService;

    @PostMapping
    public ResponseEntity<ChargeDto> postCharge(@Valid @RequestBody PostChargeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chargeService.postCharge(request));
    }

    @GetMapping("/encounter/{encounterId}")
    public ResponseEntity<List<ChargeDto>> getChargesByEncounter(@PathVariable UUID encounterId) {
        return ResponseEntity.ok(chargeService.getChargesForEncounter(encounterId));
    }
}
