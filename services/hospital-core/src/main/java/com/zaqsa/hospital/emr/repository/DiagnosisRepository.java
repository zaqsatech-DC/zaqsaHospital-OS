package com.zaqsa.hospital.emr.repository;

import com.zaqsa.hospital.emr.entity.Diagnosis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DiagnosisRepository extends JpaRepository<Diagnosis, UUID> {

    Optional<Diagnosis> findByIdAndTenantId(UUID id, String tenantId);

    List<Diagnosis> findByEncounterIdAndTenantIdOrderByIsPrimaryDescDiagnosedAtDesc(UUID encounterId, String tenantId);

    List<Diagnosis> findByPatientIdAndTenantIdOrderByDiagnosedAtDesc(UUID patientId, String tenantId);
}
