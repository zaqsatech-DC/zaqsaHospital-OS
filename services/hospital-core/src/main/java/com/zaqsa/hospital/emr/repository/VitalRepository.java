package com.zaqsa.hospital.emr.repository;

import com.zaqsa.hospital.emr.entity.Vital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VitalRepository extends JpaRepository<Vital, UUID> {

    Optional<Vital> findByIdAndTenantId(UUID id, String tenantId);

    List<Vital> findByEncounterIdAndTenantIdOrderByRecordedAtDesc(UUID encounterId, String tenantId);

    List<Vital> findByPatientIdAndTenantIdOrderByRecordedAtDesc(UUID patientId, String tenantId);
}
