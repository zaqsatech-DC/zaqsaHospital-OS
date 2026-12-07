package com.zaqsa.hospital.appointment.controller;

import com.zaqsa.hospital.appointment.dto.*;
import com.zaqsa.hospital.appointment.service.AppointmentService;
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
@RequestMapping("/appointments")
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Book, manage, and track patient appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @PostMapping
    @Operation(summary = "Book a new appointment with atomic slot locking")
    public ResponseEntity<AppointmentDto> bookAppointment(@Valid @RequestBody BookAppointmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.book(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get appointment details by ID")
    public ResponseEntity<AppointmentDto> getAppointment(@PathVariable Long id) {
        return ResponseEntity.ok(appointmentService.getById(id));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Update appointment status (check-in, complete, cancel, etc.)")
    public ResponseEntity<AppointmentDto> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest request) {
        return ResponseEntity.ok(appointmentService.updateStatus(id, request));
    }

    @PostMapping("/{id}/reschedule")
    @Operation(summary = "Reschedule an existing appointment to a new slot")
    public ResponseEntity<AppointmentDto> rescheduleAppointment(
            @PathVariable Long id,
            @Valid @RequestBody RescheduleRequest request) {
        return ResponseEntity.ok(appointmentService.reschedule(id, request));
    }

    @PostMapping("/{id}/token")
    @Operation(summary = "Generate or retrieve sequential daily department token for an appointment")
    public ResponseEntity<TokenResponse> generateToken(@PathVariable Long id) {
        return ResponseEntity.ok(appointmentService.generateToken(id));
    }

    @GetMapping("/queue/{departmentId}")
    @Operation(summary = "Get active department queue for a date (defaults to today)")
    public ResponseEntity<List<AppointmentDto>> getDepartmentQueue(
            @PathVariable Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(appointmentService.getDepartmentQueue(departmentId, date));
    }

    @GetMapping("/doctor/{doctorId}")
    @Operation(summary = "Get all appointments for a doctor on a date (defaults to today)")
    public ResponseEntity<List<AppointmentDto>> getDoctorAppointments(
            @PathVariable Long doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(appointmentService.getDoctorAppointments(doctorId, date));
    }
}
