package com.zaqsa.hospital.hr.controller;

import com.zaqsa.hospital.hr.dto.LeaveRequestDto;
import com.zaqsa.hospital.hr.entity.LeaveStatus;
import com.zaqsa.hospital.hr.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/hr/leaves", "/hr/leaves"})
@RequiredArgsConstructor
@Tag(name = "Leave Management", description = "Apply, approve, reject, and query staff leave requests")
public class LeaveController {

    private final LeaveService leaveService;

    @PostMapping
    @Operation(summary = "Apply for leave")
    public ResponseEntity<LeaveRequestDto> applyLeave(@Valid @RequestBody LeaveRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveService.applyLeave(request));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a pending leave request")
    public ResponseEntity<LeaveRequestDto> approveLeave(
            @PathVariable Long id,
            @RequestParam(required = false) Long approverId) {
        return ResponseEntity.ok(leaveService.approveLeave(id, approverId));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a pending leave request")
    public ResponseEntity<LeaveRequestDto> rejectLeave(
            @PathVariable Long id,
            @RequestParam(required = false) Long approverId) {
        return ResponseEntity.ok(leaveService.rejectLeave(id, approverId));
    }

    @GetMapping
    @Operation(summary = "List leave requests for the tenant")
    public ResponseEntity<List<LeaveRequestDto>> listLeaves(
            @RequestParam(required = false) LeaveStatus status) {
        return ResponseEntity.ok(leaveService.listLeaveRequests(status));
    }

    @GetMapping("/staff/{staffId}")
    @Operation(summary = "List leave requests for a staff member")
    public ResponseEntity<List<LeaveRequestDto>> getStaffLeaves(@PathVariable Long staffId) {
        return ResponseEntity.ok(leaveService.getStaffLeaveRequests(staffId));
    }
}
