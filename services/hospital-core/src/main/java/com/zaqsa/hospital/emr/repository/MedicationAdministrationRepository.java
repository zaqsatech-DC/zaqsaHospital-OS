package com.zaqsa.hospital.emr.repository;

import com.zaqsa.hospital.emr.entity.MedicationAdministration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MedicationAdministrationRepository extends JpaRepository<MedicationAdministration, UUID> {

    Optional<MedicationAdministration> findByIdAndTenantId(UUID id, String tenantId);

    List<MedicationAdministration> findByMedicationOrderIdAndTenantIdOrderByScheduledAtAsc(
        UUID medicationOrderId,
        String tenantId
    );

    List<MedicationAdministration> findByEncounterIdAndTenantIdOrderByScheduledAtDesc(UUID encounterId, String tenantId);

    List<MedicationAdministration> findByStatusAndEscalatedFalseAndScheduledAtBefore(
        String status,
        Instant cutoffTime
    );
}
