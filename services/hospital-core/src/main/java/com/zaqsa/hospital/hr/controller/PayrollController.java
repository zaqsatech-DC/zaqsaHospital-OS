package com.zaqsa.hospital.hr.controller;

import com.zaqsa.hospital.hr.dto.PayrollItemDto;
import com.zaqsa.hospital.hr.dto.PayrollRunDto;
import com.zaqsa.hospital.hr.dto.PayrollRunRequest;
import com.zaqsa.hospital.hr.service.PayrollService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/hr/payroll", "/hr/payroll"})
@RequiredArgsConstructor
@Tag(name = "Payroll Management", description = "Payroll runs, approval, disbursement, and role-restricted payslips")
public class PayrollController {

    private final PayrollService payrollService;

    @PostMapping("/runs")
    @Operation(summary = "Run payroll for a month and year (HR/Finance/Payroll Admin only)")
    public ResponseEntity<PayrollRunDto> runPayroll(@Valid @RequestBody PayrollRunRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(payrollService.runPayroll(request));
    }

    @PostMapping("/runs/{runId}/approve")
    @Operation(summary = "Approve a DRAFT payroll run")
    public ResponseEntity<PayrollRunDto> approvePayroll(@PathVariable Long runId) {
        return ResponseEntity.ok(payrollService.approvePayroll(runId));
    }

    @PostMapping("/runs/{runId}/disburse")
    @Operation(summary = "Disburse an APPROVED payroll run")
    public ResponseEntity<PayrollRunDto> disbursePayroll(@PathVariable Long runId) {
        return ResponseEntity.ok(payrollService.disbursePayroll(runId));
    }

    @GetMapping("/runs/{runId}")
    @Operation(summary = "Get payroll run with items")
    public ResponseEntity<PayrollRunDto> getPayrollRun(@PathVariable Long runId) {
        return ResponseEntity.ok(payrollService.getPayrollRun(runId));
    }

    @GetMapping("/runs")
    @Operation(summary = "List payroll runs")
    public ResponseEntity<List<PayrollRunDto>> listPayrollRuns() {
        return ResponseEntity.ok(payrollService.listPayrollRuns());
    }

    @GetMapping("/staff/{staffId}/payslips")
    @Operation(summary = "Get payslips for a staff member (admin or self only)")
    public ResponseEntity<List<PayrollItemDto>> getStaffPayslips(@PathVariable Long staffId) {
        return ResponseEntity.ok(payrollService.getStaffPayslips(staffId));
    }
}
