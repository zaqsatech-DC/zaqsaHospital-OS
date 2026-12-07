package com.zaqsa.hospital.inventory.controller;

import com.zaqsa.hospital.inventory.dto.BiomedicalAssetCreateDto;
import com.zaqsa.hospital.inventory.dto.BiomedicalAssetDto;
import com.zaqsa.hospital.inventory.entity.BiomedicalAsset;
import com.zaqsa.hospital.inventory.service.BiomedicalAssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/v1/biomedical-assets", "/inventory/biomedical-assets"})
@RequiredArgsConstructor
@Tag(name = "Biomedical Assets", description = "Biomedical equipment registry, calibration, and maintenance")
public class BiomedicalAssetController {

    private final BiomedicalAssetService assetService;

    @PostMapping
    @Operation(summary = "Register a biomedical asset")
    public ResponseEntity<BiomedicalAssetDto> registerAsset(@Valid @RequestBody BiomedicalAssetCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assetService.registerAsset(dto));
    }

    @GetMapping
    @Operation(summary = "List biomedical assets for a branch")
    public ResponseEntity<List<BiomedicalAssetDto>> listAssets(@RequestParam Long branchId,
                                                               @RequestParam(required = false) BiomedicalAsset.Status status) {
        return ResponseEntity.ok(assetService.listAssets(branchId, status));
    }

    @PostMapping("/{id}/maintenance")
    @Operation(summary = "Schedule maintenance for a biomedical asset")
    public ResponseEntity<BiomedicalAssetDto> scheduleMaintenance(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nextCalibration) {
        return ResponseEntity.ok(assetService.scheduleMaintenance(id, nextCalibration));
    }

    @PostMapping("/{id}/quarantine")
    @Operation(summary = "Quarantine or condemn a biomedical asset")
    public ResponseEntity<BiomedicalAssetDto> quarantineAsset(@PathVariable Long id,
                                                              @RequestParam(defaultValue = "false") boolean condemn) {
        return ResponseEntity.ok(assetService.quarantineAsset(id, condemn));
    }

    @PostMapping("/{id}/release")
    @Operation(summary = "Release a biomedical asset back to operational status")
    public ResponseEntity<BiomedicalAssetDto> releaseAsset(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate calibratedDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nextCalibration) {
        return ResponseEntity.ok(assetService.releaseAsset(id, calibratedDate, nextCalibration));
    }
}
