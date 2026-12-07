package com.zaqsa.hospital.pharmacy.controller;

import com.zaqsa.hospital.pharmacy.dto.StockAlertDto;
import com.zaqsa.hospital.pharmacy.service.StockAlertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/pharmacy/alerts")
@RequiredArgsConstructor
@Tag(name = "Stock Alerts", description = "Low stock and near-expiry alerts")
public class AlertController {

    private final StockAlertService stockAlertService;

    @GetMapping
    @Operation(summary = "Get items at/below reorder level and items expiring within 30 days")
    public ResponseEntity<List<StockAlertDto>> getAlerts() {
        return ResponseEntity.ok(stockAlertService.getAllAlerts());
    }
}
