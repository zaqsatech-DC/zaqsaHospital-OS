package com.zaqsa.hospital.radiology.controller;

import com.zaqsa.hospital.radiology.dto.RadiologyReportDto;
import com.zaqsa.hospital.radiology.dto.RadiologyReportRequest;
import com.zaqsa.hospital.radiology.service.RadiologyReportService;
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
@RequestMapping({"/api/v1/radiology/reports", "/radiology/reports"})
@RequiredArgsConstructor
@Tag(name = "Radiology Reports", description = "Versioned radiology reporting, signing, amendment, and release")
public class RadiologyReportController {

    private final RadiologyReportService reportService;

    @PostMapping("/order/{orderId}")
    @Operation(summary = "Create initial radiology report for an acquired order")
    public ResponseEntity<RadiologyReportDto> createReport(
            @PathVariable Long orderId,
            @Valid @RequestBody RadiologyReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.createReport(orderId, request));
    }

    @PostMapping("/order/{orderId}/amend")
    @Operation(summary = "Create a new amended version of the radiology report")
    public ResponseEntity<RadiologyReportDto> amendReport(
            @PathVariable Long orderId,
            @Valid @RequestBody RadiologyReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.amendReport(orderId, request));
    }

    @PutMapping("/{reportId}/sign")
    @Operation(summary = "Sign a radiology report and archive to MinIO")
    public ResponseEntity<RadiologyReportDto> signReport(
            @PathVariable Long reportId,
            @RequestParam Long signedBy) {
        return ResponseEntity.ok(reportService.signReport(reportId, signedBy));
    }

    @PutMapping("/{reportId}/release")
    @Operation(summary = "Release a signed radiology report and publish RabbitMQ event")
    public ResponseEntity<RadiologyReportDto> releaseReport(@PathVariable Long reportId) {
        return ResponseEntity.ok(reportService.releaseReport(reportId));
    }

    @GetMapping("/order/{orderId}/current")
    @Operation(summary = "Get the current active radiology report for an order")
    public ResponseEntity<RadiologyReportDto> getCurrentReport(@PathVariable Long orderId) {
        return ResponseEntity.ok(reportService.getCurrentReport(orderId));
    }

    @GetMapping("/order/{orderId}/history")
    @Operation(summary = "Get all versions of radiology reports for an order")
    public ResponseEntity<List<RadiologyReportDto>> getReportHistory(@PathVariable Long orderId) {
        return ResponseEntity.ok(reportService.getReportHistory(orderId));
    }
}
