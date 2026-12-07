package com.zaqsa.hospital.patient.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.patient.dto.ConsentDto;
import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientConsent;
import com.zaqsa.hospital.patient.exception.PatientNotFoundException;
import com.zaqsa.hospital.patient.mapper.PatientMapper;
import com.zaqsa.hospital.patient.repository.PatientConsentRepository;
import com.zaqsa.hospital.patient.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ConsentService {

    private final PatientRepository patientRepository;
    private final PatientConsentRepository consentRepository;
    private final PatientMapper patientMapper;

    @Transactional(readOnly = true)
    public List<ConsentDto> getConsents(UUID patientId) {
        String tenantId = TenantContext.requireTenantId();
        ensurePatientExists(patientId, tenantId);
        return consentRepository.findByPatientIdAndTenantIdOrderByGrantedAtDesc(patientId, tenantId)
                .stream()
                .map(patientMapper::toConsentDto)
                .toList();
    }

    public ConsentDto recordConsent(UUID patientId, ConsentDto request) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(patientId));

        PatientConsent consent = patientMapper.toConsentEntity(request);
        consent.setTenantId(tenantId);
        consent.setPatient(patient);
        if (consent.getGrantedAt() == null) {
            consent.setGrantedAt(Instant.now());
        }
        if (consent.getStatus() == null) {
            consent.setStatus(PatientConsent.ConsentStatus.GRANTED);
        }

        PatientConsent saved = consentRepository.save(consent);
        log.info("Recorded consent id={} type={} for patientId={} tenantId={}",
                saved.getId(), saved.getConsentType(), patientId, tenantId);
        return patientMapper.toConsentDto(saved);
    }

    public ConsentDto revokeConsent(UUID patientId, UUID consentId, String reason) {
        String tenantId = TenantContext.requireTenantId();
        PatientConsent consent = consentRepository.findByIdAndPatientIdAndTenantId(consentId, patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException("Consent " + consentId + " for patient " + patientId));
        consent.setStatus(PatientConsent.ConsentStatus.REVOKED);
        consent.setRevokedAt(Instant.now());
        consent.setRevocationReason(reason);
        return patientMapper.toConsentDto(consentRepository.save(consent));
    }

    private void ensurePatientExists(UUID patientId, String tenantId) {
        if (patientRepository.findByIdAndTenantId(patientId, tenantId).isEmpty()) {
            throw new PatientNotFoundException(patientId);
        }
    }
}
