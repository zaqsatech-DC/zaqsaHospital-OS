package com.zaqsa.hospital.appointment.controller;

import com.zaqsa.hospital.appointment.dto.QueueDtos.*;
import com.zaqsa.hospital.appointment.exception.QueueAccessDeniedException;
import com.zaqsa.hospital.appointment.service.QueueService;
import com.zaqsa.hospital.publicportal.PublicPortalService;
import com.zaqsa.hospital.shared.security.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/queue")
@RequiredArgsConstructor
@Tag(name = "OPD Token Queue", description = "Doctor weekly OPD timings, daily sessions, and queue tokens")
public class QueueController {

    private final QueueService queueService;
    @Lazy
    private final PublicPortalService publicPortalService;

    @GetMapping("/timings")
    @Operation(summary = "List weekly OPD timings for a doctor")
    public ResponseEntity<List<TimingEntryDto>> getTimings(@RequestParam Long doctorId) {
        return ResponseEntity.ok(queueService.getTimings(doctorId));
    }

    @PutMapping("/timings/{doctorId}")
    @Operation(summary = "Save weekly OPD timings for a doctor (self or Hospital Admin only)")
    public ResponseEntity<SaveTimingsResponse> saveTimings(
            @PathVariable Long doctorId,
            @Valid @RequestBody SaveTimingsRequest req,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        enforceTimingWritePermission(doctorId, userId, userRoles);
        String actor = userId != null && !userId.isBlank() ? userId : "STAFF";
        return ResponseEntity.ok(queueService.saveTimings(doctorId, req, actor, timezone));
    }

    @GetMapping("/doctors/{doctorId}/today")
    @Operation(summary = "Get ordered sessions and queue for a doctor today (or requested date)")
    public ResponseEntity<DoctorTodayQueueDto> getDoctorTodayQueue(
            @PathVariable Long doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.getDoctorQueueForDate(doctorId, date, timezone));
    }

    @PostMapping("/doctors/{doctorId}/session")
    @Operation(summary = "Start, pause, or close a doctor's queue session")
    public ResponseEntity<SessionQueueViewDto> updateSessionStatus(
            @PathVariable Long doctorId,
            @Valid @RequestBody SessionStatusRequest req,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        String actor = userId != null && !userId.isBlank() ? userId : "STAFF";
        return ResponseEntity.ok(queueService.updateSessionStatus(
                doctorId, req.getSessionId(), req.getStatus(), timezone, actor));
    }

    @PostMapping("/tokens")
    @Operation(summary = "Issue a queue token for a doctor session")
    public ResponseEntity<QueueTokenDto> issueToken(
            @Valid @RequestBody IssueTokenRequest req,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone,
            @RequestHeader(value = "X-Queue-Opening-Minutes", required = false) Integer openingMinutesBefore,
            @RequestHeader(value = "X-Demo-Ignore-Hours", required = false) String demoIgnoreHoursHeader
    ) {
        int openingMin = openingMinutesBefore != null && openingMinutesBefore >= 0 ? openingMinutesBefore : 60;
        boolean ignoreHours = "true".equalsIgnoreCase(demoIgnoreHoursHeader);
        String actor = userId != null && !userId.isBlank() ? userId : "STAFF";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(queueService.issueToken(req, openingMin, timezone, actor, ignoreHours));
    }

    @PostMapping("/tokens/{id}/call")
    @Operation(summary = "Call a waiting token into consultation")
    public ResponseEntity<SessionQueueViewDto> callToken(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.callToken(id, timezone, actorOrDefault(userId)));
    }

    @PostMapping("/tokens/{id}/complete")
    @Operation(summary = "Mark an in-consultation token as completed")
    public ResponseEntity<SessionQueueViewDto> completeToken(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.completeToken(id, timezone, actorOrDefault(userId)));
    }

    @PostMapping("/tokens/{id}/skip")
    @Operation(summary = "Mark a waiting or called token as skipped")
    public ResponseEntity<SessionQueueViewDto> skipToken(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.skipToken(id, timezone, actorOrDefault(userId)));
    }

    @PostMapping("/tokens/{id}/recall")
    @Operation(summary = "Recall a skipped token back into the waiting list")
    public ResponseEntity<SessionQueueViewDto> recallToken(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.recallToken(id, timezone, actorOrDefault(userId)));
    }

    @PostMapping("/tokens/{id}/cancel")
    @Operation(summary = "Cancel a waiting or skipped token")
    public ResponseEntity<SessionQueueViewDto> cancelToken(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.cancelToken(id, timezone, actorOrDefault(userId)));
    }

    @PostMapping("/doctors/{doctorId}/complete-and-call-next")
    @Operation(summary = "Complete current consultation and call the next waiting token")
    public ResponseEntity<SessionQueueViewDto> completeAndCallNext(
            @PathVariable Long doctorId,
            @Valid @RequestBody SessionActionRequest req,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.completeAndCallNext(
                doctorId, req.getSessionId(), timezone, actorOrDefault(userId)));
    }

    @GetMapping("/summary/today")
    @Operation(summary = "Get hospital-wide token counts for today across all doctors and sessions")
    public ResponseEntity<TodaySummaryDto> getTodaySummary(
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.getTodaySummary(timezone));
    }

    @PostMapping("/demo/reset")
    @Operation(summary = "Reset and restore today's demo OPD queue snapshot (demo tenants only)")
    public ResponseEntity<Map<String, Object>> resetDemoQueue(
            @RequestBody(required = false) DemoQueueResetRequest req,
            @RequestHeader(value = "X-Demo-Tenant", required = false) String demoTenantHeader,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone,
            @RequestHeader(value = "X-User-Id", required = false) String userId
    ) {
        if (!"true".equalsIgnoreCase(demoTenantHeader)) {
            throw new QueueAccessDeniedException("Demo queue reset is permitted only on demonstration hospital tenants");
        }
        DemoQueueResetRequest payload = req;
        if (payload == null || payload.getDoctors() == null || payload.getDoctors().isEmpty()) {
            String tidStr = TenantContext.requireTenantId();
            payload = publicPortalService.buildDemoQueueSnapshot(Long.parseLong(tidStr));
        }
        return ResponseEntity.ok(queueService.resetDemoQueueToday(payload, timezone, actorOrDefault(userId)));
    }

    // ── Gateway-internal Public Queue Helpers (zero PII) ─────────────────────

    @GetMapping("/public/doctors/{doctorId}/status")
    @Operation(summary = "Public zero-PII queue status and weekly OPD timings for a doctor")
    public ResponseEntity<PublicDoctorStatusDto> getPublicDoctorStatus(
            @PathVariable Long doctorId,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone,
            @RequestHeader(value = "X-Queue-Opening-Minutes", required = false) Integer openingMinutesBefore,
            @RequestHeader(value = "X-Demo-Ignore-Hours", required = false) String demoIgnoreHoursHeader
    ) {
        int openingMin = openingMinutesBefore != null && openingMinutesBefore >= 0 ? openingMinutesBefore : 60;
        boolean ignoreHours = "true".equalsIgnoreCase(demoIgnoreHoursHeader);
        return ResponseEntity.ok(queueService.getPublicDoctorStatus(doctorId, openingMin, timezone, ignoreHours));
    }

    @PostMapping("/public/track")
    @Operation(summary = "Gateway-verified patient token tracker for today")
    public ResponseEntity<List<PublicTrackedTokenDto>> trackPublicTokens(
            @Valid @RequestBody PublicTrackRequest req,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.trackPublicTokens(req.getPatientUhid(), timezone));
    }

    @PostMapping("/public/cancel")
    @Operation(summary = "Gateway-verified patient token cancellation")
    public ResponseEntity<PublicTrackedTokenDto> cancelPublicToken(
            @Valid @RequestBody PublicCancelRequest req,
            @RequestHeader(value = "X-Tenant-Timezone", required = false) String timezone
    ) {
        return ResponseEntity.ok(queueService.cancelPublicToken(req.getTokenId(), req.getPatientUhid(), timezone));
    }

    private void enforceTimingWritePermission(Long doctorId, String userId, String rawRoles) {
        String rolesUpper = rawRoles != null ? rawRoles.toUpperCase(Locale.ROOT) : "";
        boolean isAdmin = rolesUpper.contains("HOSPITAL_ADMIN") || rolesUpper.contains("SUPER_ADMIN");
        if (isAdmin) return;

        boolean isDoctor = rolesUpper.contains("DOCTOR")
                || rolesUpper.contains("ATTENDING_PHYSICIAN")
                || rolesUpper.contains("SENIOR_CLINICIAN")
                || rolesUpper.contains("SURGEON")
                || rolesUpper.contains("MEDICAL_DIRECTOR");
        if (isDoctor && userId != null && userId.trim().equals(String.valueOf(doctorId))) {
            return;
        }
        throw new QueueAccessDeniedException("Only this doctor or a hospital administrator can edit OPD timings");
    }

    private String actorOrDefault(String userId) {
        return userId != null && !userId.isBlank() ? userId : "STAFF";
    }
}
