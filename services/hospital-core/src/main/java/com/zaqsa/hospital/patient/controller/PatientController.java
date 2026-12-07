package com.zaqsa.hospital.patient.controller;

import com.zaqsa.hospital.patient.dto.*;
import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientDocument;
import com.zaqsa.hospital.patient.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/patients")
@RequiredArgsConstructor
@Tag(name = "Patients", description = "Multi-tenant patient registration, demographics, allergies, consents, documents, and merge")
public class PatientController {

    private final PatientService patientService;
    private final AllergyService allergyService;
    private final ConsentService consentService;
    private final DocumentService documentService;
    private final RegistrationConfigService registrationConfigService;

    @GetMapping("/search")
    @Operation(summary = "Search patients by name, UHID, mobile, ABHA, or emergency ref within the current tenant")
    public ResponseEntity<PagedResponse<PatientSearchResponse>> searchPatients(
            @Parameter(description = "Search term (name, UHID, mobile, ABHA, temp ID)")
            @RequestParam(name = "q", defaultValue = "") String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(patientService.search(query, pageable));
    }

    @GetMapping("/config")
    @Operation(summary = "Get configurable registration rules for this hospital tenant")
    public ResponseEntity<RegistrationConfigDto> getRegistrationConfig() {
        return ResponseEntity.ok(registrationConfigService.getConfig());
    }

    @PutMapping("/config")
    @Operation(summary = "Update configurable registration rules for this hospital tenant")
    public ResponseEntity<RegistrationConfigDto> updateRegistrationConfig(@RequestBody RegistrationConfigDto request) {
        return ResponseEntity.ok(registrationConfigService.updateConfig(request));
    }

    @PostMapping("/duplicates/check")
    @Operation(summary = "Check potential duplicate patient records before registration")
    public ResponseEntity<List<PatientSearchResponse>> checkDuplicates(@RequestBody PatientRegistrationRequest request) {
        return ResponseEntity.ok(patientService.checkDuplicates(request));
    }

    @GetMapping("/duplicates")
    @Operation(summary = "List detected potential duplicate patient clusters for review")
    public ResponseEntity<List<DuplicateGroupDto>> listDuplicateClusters() {
        return ResponseEntity.ok(patientService.findDuplicateClusters());
    }

    @PostMapping("/merge")
    @Operation(summary = "Merge a duplicate source patient record into a target master patient record")
    public ResponseEntity<PatientMergeResponse> mergePatients(@Valid @RequestBody PatientMergeRequest request) {
        return ResponseEntity.ok(patientService.mergePatients(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get full patient profile by ID")
    public ResponseEntity<PatientDto> getPatientById(@PathVariable UUID id) {
        return ResponseEntity.ok(patientService.findById(id));
    }

    @GetMapping("/uhid/{uhid}")
    @Operation(summary = "Get patient details by UHID")
    public ResponseEntity<PatientDto> getPatientByUhid(@PathVariable String uhid) {
        return ResponseEntity.ok(patientService.findByUhid(uhid));
    }

    @PostMapping
    @Operation(summary = "Register a new patient and generate UHID")
    public ResponseEntity<PatientDto> registerPatient(@Valid @RequestBody PatientRegistrationRequest request) {
        PatientDto created = patientService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update patient demographics")
    public ResponseEntity<PatientDto> updatePatientDemographics(
            @PathVariable UUID id,
            @Valid @RequestBody PatientRegistrationRequest request) {
        return ResponseEntity.ok(patientService.updateDemographics(id, request));
    }

    @PutMapping("/{id}/blood-group/verify")
    @Operation(summary = "Verify blood group result for clinical use")
    public ResponseEntity<PatientDto> verifyBloodGroup(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body) {
        String bg = body.get("bloodGroup") != null ? String.valueOf(body.get("bloodGroup")) : null;
        boolean verified = body.get("verified") == null || Boolean.parseBoolean(String.valueOf(body.get("verified")));
        String verifiedBy = body.get("verifiedBy") != null ? String.valueOf(body.get("verifiedBy")) : null;
        return ResponseEntity.ok(patientService.verifyBloodGroup(id, bg, verified, verifiedBy));
    }

    @PutMapping("/{id}/allergy-status")
    @Operation(summary = "Set patient allergy status (KNOWN, NONE_KNOWN, or UNKNOWN)")
    public ResponseEntity<PatientDto> updateAllergyStatus(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body) {
        Patient.AllergyStatus status = Patient.AllergyStatus.valueOf(body.getOrDefault("allergyStatus", "UNKNOWN").toUpperCase());
        return ResponseEntity.ok(patientService.updateAllergyStatus(id, status));
    }

    @GetMapping("/{id}/allergies")
    @Operation(summary = "List allergies for a patient")
    public ResponseEntity<List<AllergyDto>> getPatientAllergies(@PathVariable UUID id) {
        return ResponseEntity.ok(allergyService.getAllergies(id));
    }

    @PostMapping("/{id}/allergies")
    @Operation(summary = "Add an allergy record for a patient")
    public ResponseEntity<AllergyDto> addPatientAllergy(
            @PathVariable UUID id,
            @Valid @RequestBody AllergyDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(allergyService.addAllergy(id, request));
    }

    @GetMapping("/{id}/consents")
    @Operation(summary = "List purpose-specific consents for a patient")
    public ResponseEntity<List<ConsentDto>> getPatientConsents(@PathVariable UUID id) {
        return ResponseEntity.ok(consentService.getConsents(id));
    }

    @PostMapping("/{id}/consents")
    @Operation(summary = "Record a purpose-specific consent for a patient")
    public ResponseEntity<ConsentDto> addPatientConsent(
            @PathVariable UUID id,
            @Valid @RequestBody ConsentDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(consentService.recordConsent(id, request));
    }

    @PutMapping("/{id}/consents/{consentId}/revoke")
    @Operation(summary = "Revoke an active consent record for a patient")
    public ResponseEntity<ConsentDto> revokePatientConsent(
            @PathVariable UUID id,
            @PathVariable UUID consentId,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(consentService.revokeConsent(id, consentId, reason));
    }

    @GetMapping("/{id}/documents")
    @Operation(summary = "List uploaded documents for a patient")
    public ResponseEntity<List<PatientDocumentDto>> listDocuments(@PathVariable UUID id) {
        return ResponseEntity.ok(documentService.listDocuments(id));
    }

    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload an identity, insurance, referral, or clinical document")
    public ResponseEntity<PatientDocumentDto> uploadDocument(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "documentType", defaultValue = "OTHER") PatientDocument.DocumentType documentType,
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "uploadedBy", required = false) String uploadedBy,
            @RequestParam(name = "notes", required = false) String notes) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentService.uploadDocument(id, file, documentType, title, uploadedBy, notes));
    }

    @GetMapping("/{id}/documents/{docId}/download")
    @Operation(summary = "Download an uploaded patient document")
    public ResponseEntity<byte[]> downloadDocument(@PathVariable UUID id, @PathVariable UUID docId) {
        DocumentService.DownloadedFile file = documentService.downloadDocument(id, docId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.fileName().replace("\"", "_") + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }

    @DeleteMapping("/{id}/documents/{docId}")
    @Operation(summary = "Remove/archive a patient document")
    public ResponseEntity<Void> deleteDocument(@PathVariable UUID id, @PathVariable UUID docId) {
        documentService.deleteDocument(id, docId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload patient photograph (requires PATIENT_PHOTO consent if configured)")
    public ResponseEntity<PatientDto> uploadPhoto(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "uploadedBy", required = false) String uploadedBy) {
        return ResponseEntity.ok(documentService.uploadPhoto(id, file, uploadedBy));
    }

    @GetMapping("/{id}/photo")
    @Operation(summary = "Retrieve patient photograph")
    public ResponseEntity<byte[]> downloadPhoto(@PathVariable UUID id) {
        DocumentService.DownloadedFile file = documentService.downloadPhoto(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }
}
