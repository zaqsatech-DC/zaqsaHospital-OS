package com.zaqsa.hospital.appointment.controller;

import com.zaqsa.hospital.appointment.dto.SlotDto;
import com.zaqsa.hospital.appointment.service.SlotService;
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
@RequestMapping("/slots")
@RequiredArgsConstructor
@Tag(name = "Appointment Slots", description = "Manage doctor appointment slots")
public class SlotController {

    private final SlotService slotService;

    @GetMapping
    @Operation(summary = "Get available slots for a doctor on a given date")
    public ResponseEntity<List<SlotDto>> getAvailableSlots(
            @RequestParam Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(slotService.getAvailableSlots(doctorId, date));
    }

    @PostMapping
    @Operation(summary = "Create one or more appointment slots")
    public ResponseEntity<List<SlotDto>> createSlots(@Valid @RequestBody List<@Valid SlotDto> slots) {
        return ResponseEntity.status(HttpStatus.CREATED).body(slotService.createSlots(slots));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Block an appointment slot")
    public ResponseEntity<SlotDto> blockSlot(
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(slotService.blockSlot(id, reason));
    }
}
