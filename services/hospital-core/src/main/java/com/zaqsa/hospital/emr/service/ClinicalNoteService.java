package com.zaqsa.hospital.emr.service;

import com.zaqsa.hospital.shared.config.MinioConfig;
import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.emr.dto.AmendNoteRequest;
import com.zaqsa.hospital.emr.dto.ClinicalNoteDto;
import com.zaqsa.hospital.emr.dto.SignNoteRequest;
import com.zaqsa.hospital.emr.entity.ClinicalNote;
import com.zaqsa.hospital.emr.exception.NoteAlreadySignedException;
import com.zaqsa.hospital.emr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.emr.exception.UnauthorizedSignatureException;
import com.zaqsa.hospital.emr.repository.ClinicalNoteRepository;
import com.zaqsa.hospital.emr.repository.EncounterRepository;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClinicalNoteService {

    private static final Set<String> AUTHORIZED_SIGN_ROLES = Set.of(
        "DOCTOR", "ATTENDING_PHYSICIAN", "SENIOR_CLINICIAN", "RESIDENT", "SURGEON"
    );

    private static final Set<String> AUTHORIZED_AMEND_ROLES = Set.of(
        "DOCTOR", "ATTENDING_PHYSICIAN", "SENIOR_CLINICIAN", "MEDICAL_DIRECTOR", "EMR_AMENDER"
    );

    private final ClinicalNoteRepository noteRepository;
    private final EncounterRepository encounterRepository;
    private final MinioConfig minioConfig;
    private final MinioClient minioClient;

    @Transactional
    public ClinicalNoteDto createNote(ClinicalNoteDto request) {
        String tenantId = TenantContext.getCurrentTenant();

        encounterRepository.findByIdAndTenantId(request.getEncounterId(), tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Encounter not found: " + request.getEncounterId()));

        ClinicalNote note = ClinicalNote.builder()
            .tenantId(tenantId)
            .encounterId(request.getEncounterId())
            .noteGroupId(UUID.randomUUID())
            .version(1)
            .isCurrent(true)
            .noteType(request.getNoteType())
            .subjective(request.getSubjective())
            .objective(request.getObjective())
            .assessment(request.getAssessment())
            .plan(request.getPlan())
            .content(request.getContent())
            .authorId(request.getAuthorId())
            .isSigned(false)
            .build();

        ClinicalNote saved = noteRepository.save(note);
        log.info("Created clinical note id={}, groupId={}, v1, tenant={}", saved.getId(), saved.getNoteGroupId(), tenantId);
        return toDto(saved);
    }

    @Transactional
    public ClinicalNoteDto signNote(UUID noteId, SignNoteRequest request) {
        String tenantId = TenantContext.getCurrentTenant();
        ClinicalNote note = noteRepository.findByIdAndTenantId(noteId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Clinical note not found: " + noteId));

        if (Boolean.TRUE.equals(note.getIsSigned())) {
            throw new NoteAlreadySignedException("Clinical note is already signed: " + noteId);
        }
        if (!Boolean.TRUE.equals(note.getIsCurrent())) {
            throw new IllegalStateException("Cannot sign a superseded note version: " + noteId);
        }

        boolean isAuthor = note.getAuthorId().equals(request.getSignerId());
        boolean hasAuthorizedRole = AUTHORIZED_SIGN_ROLES.contains(request.getSignerRole().toUpperCase());
        if (!isAuthor && !hasAuthorizedRole) {
            throw new UnauthorizedSignatureException(
                "User " + request.getSignerId() + " with role " + request.getSignerRole() + " is not authorized to sign this note"
            );
        }

        Instant signedAt = Instant.now();
        String signatureHash = computeSignatureHash(note, request.getSignerId(), signedAt);

        String objectKey = String.format("%s/encounters/%s/notes/%s_v%d.bin",
            tenantId, note.getEncounterId(), note.getNoteGroupId(), note.getVersion());
        byte[] payloadBytes;
        String contentType;
        if (request.getSignedDocumentBase64() != null && !request.getSignedDocumentBase64().isBlank()) {
            payloadBytes = Base64.getDecoder().decode(request.getSignedDocumentBase64());
            contentType = "application/pdf";
        } else {
            String snapshot = String.format("noteId=%s|groupId=%s|v=%d|signedBy=%s|signedAt=%s|hash=%s",
                note.getId(), note.getNoteGroupId(), note.getVersion(), request.getSignerId(), signedAt, signatureHash);
            payloadBytes = snapshot.getBytes(StandardCharsets.UTF_8);
            contentType = "text/plain";
        }
        minioConfig.uploadObject(minioClient, minioConfig.getEmrBucket(), objectKey, payloadBytes, contentType);

        note.setIsSigned(true);
        note.setSignedBy(request.getSignerId());
        note.setSignedAt(signedAt);
        note.setSignatureHash(signatureHash);
        note.setDocumentObjectKey(objectKey);

        ClinicalNote saved = noteRepository.save(note);
        log.info("Signed clinical note id={}, signedBy={}, tenant={}", saved.getId(), request.getSignerId(), tenantId);
        return toDto(saved);
    }

    /**
     * Amends an existing note by marking the current version is_current=false
     * and inserting a new version row (audit trail preserved).
     */
    @Transactional
    public ClinicalNoteDto amendNote(UUID noteId, AmendNoteRequest request) {
        String tenantId = TenantContext.getCurrentTenant();
        ClinicalNote existing = noteRepository.findByIdAndTenantId(noteId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Clinical note not found: " + noteId));

        if (!Boolean.TRUE.equals(existing.getIsCurrent())) {
            throw new IllegalStateException("Only the current version of a clinical note can be amended");
        }

        boolean isAuthor = existing.getAuthorId().equals(request.getAmendedBy());
        boolean hasAmendRole = AUTHORIZED_AMEND_ROLES.contains(request.getClinicianRole().toUpperCase());
        if (!isAuthor && !hasAmendRole) {
            throw new UnauthorizedSignatureException(
                "User " + request.getAmendedBy() + " with role " + request.getClinicianRole() + " is not authorized to amend this note"
            );
        }

        existing.setIsCurrent(false);
        noteRepository.save(existing);

        ClinicalNote amended = ClinicalNote.builder()
            .tenantId(tenantId)
            .encounterId(existing.getEncounterId())
            .noteGroupId(existing.getNoteGroupId())
            .version(existing.getVersion() + 1)
            .isCurrent(true)
            .noteType(existing.getNoteType())
            .subjective(request.getSubjective() != null ? request.getSubjective() : existing.getSubjective())
            .objective(request.getObjective() != null ? request.getObjective() : existing.getObjective())
            .assessment(request.getAssessment() != null ? request.getAssessment() : existing.getAssessment())
            .plan(request.getPlan() != null ? request.getPlan() : existing.getPlan())
            .content(request.getContent() != null ? request.getContent() : existing.getContent())
            .authorId(request.getAmendedBy())
            .isSigned(false)
            .amendedFromNoteId(existing.getId())
            .amendmentReason(request.getAmendmentReason())
            .build();

        ClinicalNote saved = noteRepository.save(amended);
        log.info("Amended clinical note groupId={}, newVersion={}, oldId={}, newId={}, tenant={}",
            saved.getNoteGroupId(), saved.getVersion(), existing.getId(), saved.getId(), tenantId);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ClinicalNoteDto> getCurrentNotesForEncounter(UUID encounterId) {
        String tenantId = TenantContext.getCurrentTenant();
        return noteRepository.findByEncounterIdAndTenantIdAndIsCurrentTrueOrderByCreatedAtDesc(encounterId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ClinicalNoteDto> getNoteHistory(UUID noteGroupId) {
        String tenantId = TenantContext.getCurrentTenant();
        return noteRepository.findByNoteGroupIdAndTenantIdOrderByVersionAsc(noteGroupId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    private String computeSignatureHash(ClinicalNote note, UUID signerId, Instant signedAt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String raw = note.getId() + "|" + note.getVersion() + "|" + signerId + "|" + signedAt
                + "|" + note.getContent() + "|" + note.getAssessment() + "|" + note.getPlan();
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute signature hash", ex);
        }
    }

    private ClinicalNoteDto toDto(ClinicalNote n) {
        return ClinicalNoteDto.builder()
            .id(n.getId())
            .tenantId(n.getTenantId())
            .encounterId(n.getEncounterId())
            .noteGroupId(n.getNoteGroupId())
            .version(n.getVersion())
            .isCurrent(n.getIsCurrent())
            .noteType(n.getNoteType())
            .subjective(n.getSubjective())
            .objective(n.getObjective())
            .assessment(n.getAssessment())
            .plan(n.getPlan())
            .content(n.getContent())
            .authorId(n.getAuthorId())
            .isSigned(n.getIsSigned())
            .signedBy(n.getSignedBy())
            .signedAt(n.getSignedAt())
            .signatureHash(n.getSignatureHash())
            .documentObjectKey(n.getDocumentObjectKey())
            .amendedFromNoteId(n.getAmendedFromNoteId())
            .amendmentReason(n.getAmendmentReason())
            .createdAt(n.getCreatedAt())
            .build();
    }
}
