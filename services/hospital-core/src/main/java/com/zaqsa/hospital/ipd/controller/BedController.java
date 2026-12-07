package com.zaqsa.hospital.ipd.controller;

import com.zaqsa.hospital.ipd.dto.BedBoardDto;
import com.zaqsa.hospital.ipd.dto.BedDto;
import com.zaqsa.hospital.ipd.dto.ReleaseBedRequest;
import com.zaqsa.hospital.ipd.dto.ReserveBedRequest;
import com.zaqsa.hospital.ipd.entity.BedType;
import com.zaqsa.hospital.ipd.service.BedBoardService;
import com.zaqsa.hospital.ipd.service.BedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/ipd/beds")
@RequiredArgsConstructor
@Tag(name = "Bed Management", description = "Real-time bed board, atomic reservation, and housekeeping-verified release")
public class BedController {

    private final BedService bedService;
    private final BedBoardService bedBoardService;

    @GetMapping("/board")
    @Operation(summary = "Get real-time occupancy bed board summary across all wards")
    public ResponseEntity<BedBoardDto> getBedBoard() {
        return ResponseEntity.ok(bedBoardService.getBedBoard());
    }

    @GetMapping("/available")
    @Operation(summary = "List available beds optionally filtered by ward and bed type")
    public ResponseEntity<List<BedDto>> getAvailableBeds(
            @RequestParam(required = false) UUID wardId,
            @RequestParam(required = false) BedType bedType) {
        return ResponseEntity.ok(bedService.getAvailableBeds(wardId, bedType));
    }

    @PostMapping("/{id}/reserve")
    @Operation(summary = "Atomically reserve an available bed using pessimistic locking")
    public ResponseEntity<BedDto> reserveBed(
            @PathVariable UUID id,
            @Valid @RequestBody ReserveBedRequest request) {
        return ResponseEntity.ok(bedService.reserveBed(id, request));
    }

    @PostMapping("/{id}/release")
    @Operation(summary = "Release a bed to AVAILABLE (requires housekeeping verification if BEING_CLEANED)")
    public ResponseEntity<BedDto> releaseBed(
            @PathVariable UUID id,
            @Valid @RequestBody ReleaseBedRequest request) {
        return ResponseEntity.ok(bedService.releaseBed(id, request));
    }
}
