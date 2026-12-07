package com.zaqsa.hospital.hr.controller;

import com.zaqsa.hospital.hr.dto.AttendanceLogDto;
import com.zaqsa.hospital.hr.dto.BiometricPunchRequest;
import com.zaqsa.hospital.hr.dto.EmployeeAttendanceSummaryDto;
import com.zaqsa.hospital.hr.dto.EnrollBiometricRequest;
import com.zaqsa.hospital.hr.dto.StaffBiometricDto;
import com.zaqsa.hospital.hr.service.AttendanceService;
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
@RequestMapping({"/api/v1/hr/attendance", "/hr/attendance"})
@RequiredArgsConstructor
@Tag(name = "Biometric Attendance", description = "Fingerprint enrollment and timestamped biometric check-in/out for every employee")
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PostMapping("/enroll")
    @Operation(summary = "Enroll a fingerprint biometric template for an employee")
    public ResponseEntity<StaffBiometricDto> enroll(@Valid @RequestBody EnrollBiometricRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(attendanceService.enrollFingerprint(request));
    }

    @GetMapping("/templates")
    @Operation(summary = "List enrolled fingerprint templates")
    public ResponseEntity<List<StaffBiometricDto>> listTemplates(@RequestParam(required = false) Long staffId) {
        return ResponseEntity.ok(attendanceService.listEnrolledTemplates(staffId));
    }

    @DeleteMapping("/templates/{id}")
    @Operation(summary = "Revoke/deactivate a biometric fingerprint template")
    public ResponseEntity<Void> deactivateTemplate(@PathVariable Long id) {
        attendanceService.deactivateTemplate(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/punch")
    @Operation(summary = "Record timestamped biometric fingerprint check-in or check-out")
    public ResponseEntity<AttendanceLogDto> punch(@RequestBody BiometricPunchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(attendanceService.recordFingerprintPunch(request));
    }

    @GetMapping("/logs")
    @Operation(summary = "List timestamped fingerprint attendance punches for a date")
    public ResponseEntity<List<AttendanceLogDto>> listLogs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long staffId) {
        return ResponseEntity.ok(attendanceService.getDailyLogs(date, staffId));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get daily biometric attendance status and timestamps for every active employee")
    public ResponseEntity<List<EmployeeAttendanceSummaryDto>> dailySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(attendanceService.getDailySummaryForAllEmployees(date));
    }
}
