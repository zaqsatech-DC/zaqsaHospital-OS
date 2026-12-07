package com.zaqsa.hospital.patient.repository;

import com.zaqsa.hospital.patient.entity.PatientAllergy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientAllergyRepository extends JpaRepository<PatientAllergy, UUID> {

    List<PatientAllergy> findByPatientIdAndTenantIdOrderByCreatedAtDesc(UUID patientId, String tenantId);

    List<PatientAllergy> findByPatientIdAndTenantIdAndActiveTrue(UUID patientId, String tenantId);

    Optional<PatientAllergy> findByIdAndPatientIdAndTenantId(UUID id, UUID patientId, String tenantId);
}
