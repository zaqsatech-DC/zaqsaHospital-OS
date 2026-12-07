package com.zaqsa.hospital.patient.service;

import com.zaqsa.hospital.shared.config.MinioConfig;
import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.patient.dto.PatientDocumentDto;
import com.zaqsa.hospital.patient.dto.PatientDto;
import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientConsent;
import com.zaqsa.hospital.patient.entity.PatientDocument;
import com.zaqsa.hospital.patient.entity.PatientRegistrationConfig;
import com.zaqsa.hospital.patient.exception.PatientNotFoundException;
import com.zaqsa.hospital.patient.mapper.PatientMapper;
import com.zaqsa.hospital.patient.repository.PatientConsentRepository;
import com.zaqsa.hospital.patient.repository.PatientDocumentRepository;
import com.zaqsa.hospital.patient.repository.PatientRepository;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DocumentService {

    private final PatientRepository patientRepository;
    private final PatientDocumentRepository documentRepository;
    private final PatientConsentRepository consentRepository;
    private final RegistrationConfigService configService;
    private final MinioConfig minioConfig;
    private final MinioClient minioClient;
    private final PatientMapper patientMapper;

    public record DownloadedFile(byte[] bytes, String fileName, String contentType) {}

    @Transactional(readOnly = true)
    public List<PatientDocumentDto> listDocuments(UUID patientId) {
        String tenantId = TenantContext.requireTenantId();
        ensurePatientExists(patientId, tenantId);
        return documentRepository.findByPatientIdAndTenantIdAndActiveTrueOrderByCreatedAtDesc(patientId, tenantId)
                .stream()
                .map(patientMapper::toDocumentDto)
                .toList();
    }

    public PatientDocumentDto uploadDocument(UUID patientId,
                                             MultipartFile file,
                                             PatientDocument.DocumentType documentType,
                                             String title,
                                             String uploadedBy,
                                             String notes) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(patientId));

        if (file == null || file.isEmpty()) {
            throw new IllegalStateException("Uploaded file cannot be empty.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.bin";
        String safeName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
        String objectKey = String.format("tenants/%s/patients/%s/%s_%s", tenantId, patientId, UUID.randomUUID(), safeName);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read uploaded file bytes", ex);
        }

        minioConfig.uploadObject(minioClient, minioConfig.getPatientBucket(), objectKey, bytes, contentType);

        PatientDocument doc = PatientDocument.builder()
                .tenantId(tenantId)
                .patient(patient)
                .documentType(documentType != null ? documentType : PatientDocument.DocumentType.OTHER)
                .title(title != null && !title.isBlank() ? title.trim() : originalName)
                .fileName(originalName)
                .contentType(contentType)
                .fileSize(bytes.length)
                .objectKey(objectKey)
                .uploadedBy(uploadedBy)
                .notes(notes)
                .active(true)
                .build();

        PatientDocument saved = documentRepository.save(doc);
        log.info("Stored document id={} type={} patientId={} size={}", saved.getId(), saved.getDocumentType(), patientId, bytes.length);
        return patientMapper.toDocumentDto(saved);
    }

    @Transactional(readOnly = true)
    public DownloadedFile downloadDocument(UUID patientId, UUID documentId) {
        String tenantId = TenantContext.requireTenantId();
        PatientDocument doc = documentRepository.findByIdAndPatientIdAndTenantId(documentId, patientId, tenantId)
                .filter(PatientDocument::isActive)
                .orElseThrow(() -> new PatientNotFoundException("Document " + documentId + " for patient " + patientId));
        byte[] bytes = minioConfig.downloadObject(minioClient, minioConfig.getPatientBucket(), doc.getObjectKey());
        return new DownloadedFile(bytes, doc.getFileName(), doc.getContentType());
    }

    public void deleteDocument(UUID patientId, UUID documentId) {
        String tenantId = TenantContext.requireTenantId();
        PatientDocument doc = documentRepository.findByIdAndPatientIdAndTenantId(documentId, patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException("Document " + documentId + " for patient " + patientId));
        doc.setActive(false);
        documentRepository.save(doc);
        minioConfig.deleteObject(minioClient, minioConfig.getPatientBucket(), doc.getObjectKey());
    }

    public PatientDto uploadPhoto(UUID patientId, MultipartFile file, String uploadedBy) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(patientId));

        PatientRegistrationConfig cfg = configService.getOrCreateEntity();
        if (cfg.isRequirePhotoConsent()) {
            Optional<PatientConsent> latestPhotoConsent = consentRepository
                    .findTopByPatientIdAndTenantIdAndConsentTypeOrderByGrantedAtDesc(
                            patientId, tenantId, PatientConsent.ConsentType.PATIENT_PHOTO);
            boolean granted = latestPhotoConsent
                    .map(c -> c.getStatus() == PatientConsent.ConsentStatus.GRANTED
                            && (c.getExpiresAt() == null || c.getExpiresAt().isAfter(Instant.now())))
                    .orElse(false);
            if (!granted) {
                throw new IllegalStateException("Patient photograph upload requires an active GRANTED PATIENT_PHOTO consent record.");
            }
        }

        if (file == null || file.isEmpty()) {
            throw new IllegalStateException("Photograph file cannot be empty.");
        }
        String ct = file.getContentType() != null ? file.getContentType() : "image/jpeg";
        if (!ct.startsWith("image/")) {
            throw new IllegalStateException("Patient photograph must be an image file (JPEG, PNG, WebP).");
        }

        // Archive previous photo documents cleanly so latest is unambiguous
        documentRepository.findTopByPatientIdAndTenantIdAndDocumentTypeAndActiveTrueOrderByCreatedAtDesc(
                patientId, tenantId, PatientDocument.DocumentType.PATIENT_PHOTO
        ).ifPresent(prev -> {
            prev.setActive(false);
            documentRepository.save(prev);
        });

        uploadDocument(patientId, file, PatientDocument.DocumentType.PATIENT_PHOTO, "Patient Photograph", uploadedBy, "Profile photograph");
        patient.setPhotoUrl("/patients/" + patientId + "/photo?v=" + Instant.now().toEpochMilli());
        Patient updated = patientRepository.save(patient);
        return patientMapper.toDto(updated);
    }

    @Transactional(readOnly = true)
    public DownloadedFile downloadPhoto(UUID patientId) {
        String tenantId = TenantContext.requireTenantId();
        ensurePatientExists(patientId, tenantId);
        PatientDocument doc = documentRepository
                .findTopByPatientIdAndTenantIdAndDocumentTypeAndActiveTrueOrderByCreatedAtDesc(
                        patientId, tenantId, PatientDocument.DocumentType.PATIENT_PHOTO)
                .orElseThrow(() -> new PatientNotFoundException("Photo for patient " + patientId));
        byte[] bytes = minioConfig.downloadObject(minioClient, minioConfig.getPatientBucket(), doc.getObjectKey());
        return new DownloadedFile(bytes, doc.getFileName(), doc.getContentType());
    }

    private void ensurePatientExists(UUID patientId, String tenantId) {
        if (patientRepository.findByIdAndTenantId(patientId, tenantId).isEmpty()) {
            throw new PatientNotFoundException(patientId);
        }
    }
}
