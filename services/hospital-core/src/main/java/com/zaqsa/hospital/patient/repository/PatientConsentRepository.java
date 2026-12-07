package com.zaqsa.hospital.patient.repository;

import com.zaqsa.hospital.patient.entity.PatientConsent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientConsentRepository extends JpaRepository<PatientConsent, UUID> {

    List<PatientConsent> findByPatientIdAndTenantIdOrderByGrantedAtDesc(UUID patientId, String tenantId);

    Optional<PatientConsent> findTopByPatientIdAndTenantIdAndConsentTypeOrderByGrantedAtDesc(
            UUID patientId,
            String tenantId,
            PatientConsent.ConsentType consentType
    );

    Optional<PatientConsent> findByIdAndPatientIdAndTenantId(UUID id, UUID patientId, String tenantId);
}
