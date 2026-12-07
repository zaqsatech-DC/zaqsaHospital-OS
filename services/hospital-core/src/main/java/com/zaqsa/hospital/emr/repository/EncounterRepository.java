package com.zaqsa.hospital.emr.repository;

import com.zaqsa.hospital.emr.entity.Encounter;
import com.zaqsa.hospital.emr.entity.EncounterStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EncounterRepository extends JpaRepository<Encounter, UUID> {

    Optional<Encounter> findByIdAndTenantId(UUID id, String tenantId);

    List<Encounter> findByPatientIdAndTenantIdOrderByOpenedAtDesc(UUID patientId, String tenantId);

    List<Encounter> findByTenantIdAndStatusOrderByOpenedAtDesc(String tenantId, EncounterStatus status);

    List<Encounter> findByAttendingDoctorIdAndTenantIdAndStatusOrderByOpenedAtDesc(
        UUID attendingDoctorId,
        String tenantId,
        EncounterStatus status
    );
}
