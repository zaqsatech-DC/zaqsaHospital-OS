package com.zaqsa.hospital.patient.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.patient.dto.AllergyDto;
import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientAllergy;
import com.zaqsa.hospital.patient.exception.PatientNotFoundException;
import com.zaqsa.hospital.patient.mapper.PatientMapper;
import com.zaqsa.hospital.patient.repository.PatientAllergyRepository;
import com.zaqsa.hospital.patient.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AllergyService {

    private final PatientRepository patientRepository;
    private final PatientAllergyRepository allergyRepository;
    private final PatientMapper patientMapper;

    @Transactional(readOnly = true)
    public List<AllergyDto> getAllergies(UUID patientId) {
        String tenantId = TenantContext.requireTenantId();
        ensurePatientExists(patientId, tenantId);
        return allergyRepository.findByPatientIdAndTenantIdOrderByCreatedAtDesc(patientId, tenantId)
                .stream()
                .map(patientMapper::toAllergyDto)
                .toList();
    }

    public AllergyDto addAllergy(UUID patientId, AllergyDto request) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(patientId));

        PatientAllergy allergy = patientMapper.toAllergyEntity(request);
        allergy.setTenantId(tenantId);
        allergy.setPatient(patient);
        if (allergy.getVerificationStatus() == null) {
            allergy.setVerificationStatus(PatientAllergy.VerificationStatus.CONFIRMED);
        }

        PatientAllergy saved = allergyRepository.save(allergy);
        if (patient.getAllergyStatus() != Patient.AllergyStatus.KNOWN) {
            patient.setAllergyStatus(Patient.AllergyStatus.KNOWN);
            patientRepository.save(patient);
        }

        log.info("Added allergy id={} for patientId={} tenantId={}", saved.getId(), patientId, tenantId);
        return patientMapper.toAllergyDto(saved);
    }

    public void deactivateAllergy(UUID patientId, UUID allergyId) {
        String tenantId = TenantContext.requireTenantId();
        PatientAllergy allergy = allergyRepository.findByIdAndPatientIdAndTenantId(allergyId, patientId, tenantId)
                .orElseThrow(() -> new PatientNotFoundException("Allergy " + allergyId + " for patient " + patientId));
        allergy.setActive(false);
        allergyRepository.save(allergy);
    }

    private void ensurePatientExists(UUID patientId, String tenantId) {
        if (patientRepository.findByIdAndTenantId(patientId, tenantId).isEmpty()) {
            throw new PatientNotFoundException(patientId);
        }
    }
}
