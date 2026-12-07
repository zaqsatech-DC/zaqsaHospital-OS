package com.zaqsa.hospital.emr.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.emr.dto.DiagnosisDto;
import com.zaqsa.hospital.emr.entity.Diagnosis;
import com.zaqsa.hospital.emr.entity.Encounter;
import com.zaqsa.hospital.emr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.emr.repository.DiagnosisRepository;
import com.zaqsa.hospital.emr.repository.EncounterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DiagnosisService {

    private final DiagnosisRepository diagnosisRepository;
    private final EncounterRepository encounterRepository;

    @Transactional
    public DiagnosisDto addDiagnosis(DiagnosisDto request) {
        String tenantId = TenantContext.getCurrentTenant();
        Encounter encounter = encounterRepository.findByIdAndTenantId(request.getEncounterId(), tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Encounter not found: " + request.getEncounterId()));

        Diagnosis diagnosis = Diagnosis.builder()
            .tenantId(tenantId)
            .encounterId(request.getEncounterId())
            .patientId(request.getPatientId() != null ? request.getPatientId() : encounter.getPatientId())
            .icd10Code(request.getIcd10Code())
            .description(request.getDescription())
            .diagnosisType(request.getDiagnosisType())
            .isPrimary(Boolean.TRUE.equals(request.getIsPrimary()))
            .diagnosedBy(request.getDiagnosedBy())
            .diagnosedAt(request.getDiagnosedAt() != null ? request.getDiagnosedAt() : Instant.now())
            .notes(request.getNotes())
            .build();

        Diagnosis saved = diagnosisRepository.save(diagnosis);
        log.info("Added diagnosis id={}, icd10={}, encounterId={}, tenant={}",
            saved.getId(), saved.getIcd10Code(), saved.getEncounterId(), tenantId);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<DiagnosisDto> getByEncounter(UUID encounterId) {
        String tenantId = TenantContext.getCurrentTenant();
        return diagnosisRepository.findByEncounterIdAndTenantIdOrderByIsPrimaryDescDiagnosedAtDesc(encounterId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<DiagnosisDto> getByPatient(UUID patientId) {
        String tenantId = TenantContext.getCurrentTenant();
        return diagnosisRepository.findByPatientIdAndTenantIdOrderByDiagnosedAtDesc(patientId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    private DiagnosisDto toDto(Diagnosis d) {
        return DiagnosisDto.builder()
            .id(d.getId())
            .tenantId(d.getTenantId())
            .encounterId(d.getEncounterId())
            .patientId(d.getPatientId())
            .icd10Code(d.getIcd10Code())
            .description(d.getDescription())
            .diagnosisType(d.getDiagnosisType())
            .isPrimary(d.getIsPrimary())
            .diagnosedBy(d.getDiagnosedBy())
            .diagnosedAt(d.getDiagnosedAt())
            .notes(d.getNotes())
            .createdAt(d.getCreatedAt())
            .build();
    }
}
