package com.zaqsa.hospital.inventory.controller;

import com.zaqsa.hospital.inventory.dto.CssdCycleCreateDto;
import com.zaqsa.hospital.inventory.dto.CssdCycleDto;
import com.zaqsa.hospital.inventory.entity.CssdCycle;
import com.zaqsa.hospital.inventory.service.CssdService;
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
@RequestMapping({"/api/v1/cssd", "/inventory/cssd"})
@RequiredArgsConstructor
@Tag(name = "CSSD", description = "Central Sterile Services Department cycle tracking")
public class CssdController {

    private final CssdService cssdService;

    @PostMapping("/cycles")
    @Operation(summary = "Collect instrument set for sterilization")
    public ResponseEntity<CssdCycleDto> collectSet(@Valid @RequestBody CssdCycleCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cssdService.collectSet(dto));
    }

    @GetMapping("/cycles")
    @Operation(summary = "List CSSD cycles for a branch")
    public ResponseEntity<List<CssdCycleDto>> listCycles(@RequestParam Long branchId,
                                                         @RequestParam(required = false) CssdCycle.Status status) {
        return ResponseEntity.ok(cssdService.listCycles(branchId, status));
    }

    @PostMapping("/cycles/{id}/sterilize")
    @Operation(summary = "Record sterilization cycle")
    public ResponseEntity<CssdCycleDto> sterilizeSet(@PathVariable Long id,
                                                     @RequestParam String cycleNumber,
                                                     @RequestParam(required = false) String batchIndicator,
                                                     @RequestParam(required = false) Long performedBy) {
        return ResponseEntity.ok(cssdService.sterilizeSet(id, cycleNumber, batchIndicator, performedBy));
    }

    @PostMapping("/cycles/{id}/verify")
    @Operation(summary = "Verify sterilization biological/chemical indicators")
    public ResponseEntity<CssdCycleDto> verifyCycle(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate) {
        return ResponseEntity.ok(cssdService.verifyCycle(id, expiryDate));
    }

    @PostMapping("/cycles/{id}/release")
    @Operation(summary = "Release or issue verified sterile set")
    public ResponseEntity<CssdCycleDto> releaseSet(@PathVariable Long id,
                                                   @RequestParam(required = false) String issuedTo) {
        return ResponseEntity.ok(cssdService.releaseSet(id, issuedTo));
    }

    @PostMapping("/cycles/{id}/recall")
    @Operation(summary = "Recall a CSSD cycle and publish recall event")
    public ResponseEntity<CssdCycleDto> recallSet(@PathVariable Long id,
                                                  @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(cssdService.recallSet(id, reason));
    }
}
