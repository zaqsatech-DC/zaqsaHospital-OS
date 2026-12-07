package com.zaqsa.hospital.hr.controller;

import com.zaqsa.hospital.hr.dto.AssignShiftRequest;
import com.zaqsa.hospital.hr.dto.ShiftDto;
import com.zaqsa.hospital.hr.dto.StaffRosterDto;
import com.zaqsa.hospital.hr.service.RosterService;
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
@RequestMapping({"/api/v1/hr/roster", "/hr/roster"})
@RequiredArgsConstructor
@Tag(name = "Shift & Roster Management", description = "Shift definitions, roster assignments, and attendance check-in/out")
public class RosterController {

    private final RosterService rosterService;

    @PostMapping("/shifts")
    @Operation(summary = "Create a shift definition")
    public ResponseEntity<ShiftDto> createShift(@Valid @RequestBody ShiftDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rosterService.createShift(request));
    }

    @GetMapping("/shifts")
    @Operation(summary = "List shift definitions")
    public ResponseEntity<List<ShiftDto>> listShifts() {
        return ResponseEntity.ok(rosterService.listShifts());
    }

    @PostMapping("/assign")
    @Operation(summary = "Assign a shift to a staff member for a date")
    public ResponseEntity<StaffRosterDto> assignShift(@Valid @RequestBody AssignShiftRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rosterService.assignShift(request));
    }

    @PostMapping("/{rosterId}/check-in")
    @Operation(summary = "Record staff check-in for a roster entry")
    public ResponseEntity<StaffRosterDto> checkIn(@PathVariable Long rosterId) {
        return ResponseEntity.ok(rosterService.checkIn(rosterId));
    }

    @PostMapping("/{rosterId}/check-out")
    @Operation(summary = "Record staff check-out for a roster entry")
    public ResponseEntity<StaffRosterDto> checkOut(@PathVariable Long rosterId) {
        return ResponseEntity.ok(rosterService.checkOut(rosterId));
    }

    @GetMapping
    @Operation(summary = "Get all roster entries for a date")
    public ResponseEntity<List<StaffRosterDto>> getRosterByDate(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(rosterService.getRosterByDate(date));
    }

    @GetMapping("/staff/{staffId}")
    @Operation(summary = "Get roster entries for a staff member in a date range")
    public ResponseEntity<List<StaffRosterDto>> getStaffRoster(
            @PathVariable Long staffId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(rosterService.getStaffRoster(staffId, fromDate, toDate));
    }
}
