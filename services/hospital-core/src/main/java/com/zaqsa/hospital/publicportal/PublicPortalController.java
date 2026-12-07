package com.zaqsa.hospital.publicportal;

import com.zaqsa.hospital.appointment.dto.QueueDtos.PublicTrackedTokenDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Unauthenticated multi-tenant public hospital portal endpoints, previously orchestrated
 * inside Node.js api-gateway and now routed directly to the core domain modules.
 */
@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
@Tag(name = "Public Hospital Portal", description = "Unauthenticated hospital directory, OPD queue status, token issuance, and tracking")
public class PublicPortalController {

    private final PublicPortalService publicPortalService;

    @GetMapping("/hospital")
    @Operation(summary = "Resolve hospital brand profile, branches, and aggregate statistics")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> getHospital(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        Map<String, Object> bundle = publicPortalService.fetchPublicHospitalBundle(resolvedTenantId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hospital", bundle.get("hospital"));
        out.put("branches", bundle.get("branches"));
        out.put("stats", bundle.get("stats"));
        return ResponseEntity.ok(out);
    }

    @GetMapping("/departments")
    @Operation(summary = "List active clinical departments for the public hospital portal")
    @SuppressWarnings("unchecked")
    public ResponseEntity<List<Map<String, Object>>> getDepartments(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) Long branchId) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        Map<String, Object> bundle = publicPortalService.fetchPublicHospitalBundle(resolvedTenantId);
        List<Map<String, Object>> list = (List<Map<String, Object>>) bundle.get("departments");
        if (branchId != null) {
            list = list.stream()
                    .filter(d -> d.get("branchId") instanceof Number n && Objects.equals(n.longValue(), branchId))
                    .toList();
        }
        return ResponseEntity.ok(list);
    }

    @GetMapping("/doctors")
    @Operation(summary = "List active public doctor directory with branch, department, and text filters")
    @SuppressWarnings("unchecked")
    public ResponseEntity<List<Map<String, Object>>> getDoctors(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String q) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        Map<String, Object> bundle = publicPortalService.fetchPublicHospitalBundle(resolvedTenantId);
        String query = q != null ? q.trim().toLowerCase(Locale.ROOT) : "";

        List<Map<String, Object>> doctors = ((List<Map<String, Object>>) bundle.get("doctors")).stream()
                .filter(doc -> branchId == null
                        || (doc.get("branchId") instanceof Number n && Objects.equals(n.longValue(), branchId)))
                .filter(doc -> departmentId == null
                        || (doc.get("departmentId") instanceof Number n && Objects.equals(n.longValue(), departmentId)))
                .filter(doc -> {
                    if (query.isEmpty()) {
                        return true;
                    }
                    String hay = (str(doc.get("fullName")) + " " + str(doc.get("departmentName")) + " "
                            + str(doc.get("specialization")) + " " + str(doc.get("designation"))).toLowerCase(Locale.ROOT);
                    return hay.contains(query);
                })
                .toList();
        return ResponseEntity.ok(doctors);
    }

    @GetMapping("/doctors/{id}")
    @Operation(summary = "Get single doctor public profile")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> getDoctor(
            HttpServletRequest req,
            @PathVariable Long id,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        Map<String, Object> bundle = publicPortalService.fetchPublicHospitalBundle(resolvedTenantId);

        Map<String, Object> doc = ((List<Map<String, Object>>) bundle.get("doctors")).stream()
                .filter(d -> d.get("id") instanceof Number n && Objects.equals(n.longValue(), id))
                .findFirst()
                .orElse(null);

        if (doc == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Doctor not found in active public directory"));
        }

        Long docBranchId = doc.get("branchId") instanceof Number n ? n.longValue() : null;
        Map<String, Object> branch = docBranchId == null ? null : ((List<Map<String, Object>>) bundle.get("branches")).stream()
                .filter(b -> b.get("id") instanceof Number n && Objects.equals(n.longValue(), docBranchId))
                .findFirst()
                .orElse(null);

        Map<String, Object> out = new LinkedHashMap<>(doc);
        out.put("branch", branch);
        return ResponseEntity.ok(out);
    }

    @GetMapping("/catalog")
    @Operation(summary = "Public booking catalog (departments + doctors)")
    public ResponseEntity<Map<String, Object>> getCatalog(
            @RequestParam(defaultValue = "1") Long tenantId,
            @RequestParam(defaultValue = "1") Long branchId) {
        return ResponseEntity.ok(publicPortalService.getPublicCatalog(tenantId, branchId));
    }

    @GetMapping("/slots")
    @Operation(summary = "Get available appointment slots for public booking")
    public ResponseEntity<?> getSlots(
            @RequestParam(defaultValue = "1") Long tenantId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        if (doctorId == null || date == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "doctorId and date (YYYY-MM-DD) are required"));
        }
        return ResponseEntity.ok(publicPortalService.getPublicSlots(tenantId, doctorId, date));
    }

    @PostMapping("/appointments/book")
    @Operation(summary = "Public self-registration and appointment booking")
    public ResponseEntity<Map<String, Object>> bookAppointment(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId,
            @RequestBody Map<String, Object> body) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(
                req,
                hospital,
                body.get("tenantId") != null ? String.valueOf(body.get("tenantId")) : tenantId
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(publicPortalService.bookPublicAppointment(resolvedTenantId, body));
    }

    @GetMapping("/queue/doctors/{doctorId}/status")
    @Operation(summary = "Public zero-PII doctor OPD queue status and weekly timings")
    public ResponseEntity<Map<String, Object>> getQueueDoctorStatus(
            HttpServletRequest req,
            @PathVariable Long doctorId,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        return ResponseEntity.ok(publicPortalService.getPublicDoctorQueueStatus(resolvedTenantId, doctorId));
    }

    @GetMapping("/queue/display/{doctorId}")
    @Operation(summary = "Public waiting-room TV queue display payload")
    public ResponseEntity<Map<String, Object>> getQueueDisplay(
            HttpServletRequest req,
            @PathVariable Long doctorId,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        return ResponseEntity.ok(publicPortalService.getPublicDoctorDisplay(resolvedTenantId, doctorId));
    }

    @PostMapping("/queue/tokens")
    @Operation(summary = "Issue a self-service OPD queue token")
    public ResponseEntity<Map<String, Object>> issueToken(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId,
            @RequestBody Map<String, Object> body) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(publicPortalService.issuePublicToken(resolvedTenantId, body, req));
    }

    @PostMapping("/queue/track")
    @Operation(summary = "Track patient OPD tokens using UHID + last 4 digits of phone")
    public ResponseEntity<Map<String, Object>> trackTokens(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId,
            @RequestBody Map<String, Object> body) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        return ResponseEntity.ok(publicPortalService.trackPublicTokens(resolvedTenantId, body, req));
    }

    @PostMapping("/queue/cancel")
    @Operation(summary = "Cancel a waiting/skipped patient OPD token")
    public ResponseEntity<PublicTrackedTokenDto> cancelToken(
            HttpServletRequest req,
            @RequestParam(required = false) String hospital,
            @RequestParam(required = false) String tenantId,
            @RequestBody Map<String, Object> body) {
        Long resolvedTenantId = publicPortalService.resolvePublicTenantId(req, hospital, tenantId);
        return ResponseEntity.ok(publicPortalService.cancelPublicToken(resolvedTenantId, body, req));
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
