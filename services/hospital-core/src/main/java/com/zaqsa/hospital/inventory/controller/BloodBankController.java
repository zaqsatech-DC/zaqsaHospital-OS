package com.zaqsa.hospital.inventory.controller;

import com.zaqsa.hospital.inventory.dto.*;
import com.zaqsa.hospital.inventory.service.BloodBankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/blood-bank", "/inventory/blood-bank"})
@RequiredArgsConstructor
@Tag(name = "Blood Bank", description = "Donor screening, blood collection, testing, and compatibility-checked issuing")
public class BloodBankController {

    private final BloodBankService bloodBankService;

    @PostMapping("/donations")
    @Operation(summary = "Screen donor and collect blood donation")
    public ResponseEntity<BloodDonationDto> collectDonation(@Valid @RequestBody BloodDonationCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bloodBankService.screenAndCollectDonation(dto));
    }

    @PostMapping("/donations/{id}/test-result")
    @Operation(summary = "Record infectious disease screening result (CLEARED or QUARANTINED)")
    public ResponseEntity<BloodDonationDto> recordTestingResult(@PathVariable Long id,
                                                                @RequestParam boolean passed) {
        return ResponseEntity.ok(bloodBankService.recordTestingResult(id, passed));
    }

    @PostMapping("/units")
    @Operation(summary = "Create blood component unit from cleared donation")
    public ResponseEntity<BloodUnitDto> createBloodUnit(@Valid @RequestBody BloodUnitCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bloodBankService.createBloodUnit(dto));
    }

    @GetMapping("/units")
    @Operation(summary = "List available blood units in a branch")
    public ResponseEntity<List<BloodUnitDto>> listAvailableUnits(@RequestParam Long branchId,
                                                                 @RequestParam(required = false) String bloodGroup) {
        return ResponseEntity.ok(bloodBankService.listAvailableUnits(branchId, bloodGroup));
    }

    @PostMapping("/units/{id}/issue")
    @Operation(summary = "Issue blood unit to patient (blocks expired and incompatible units)")
    public ResponseEntity<BloodUnitDto> issueBloodUnit(@PathVariable Long id,
                                                       @Valid @RequestBody BloodUnitIssueDto dto) {
        return ResponseEntity.ok(bloodBankService.issueBloodUnit(id, dto));
    }
}
