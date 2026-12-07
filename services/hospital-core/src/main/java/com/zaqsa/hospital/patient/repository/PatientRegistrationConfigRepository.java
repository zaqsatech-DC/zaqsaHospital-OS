package com.zaqsa.hospital.patient.repository;

import com.zaqsa.hospital.patient.entity.PatientRegistrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientRegistrationConfigRepository extends JpaRepository<PatientRegistrationConfig, UUID> {
    Optional<PatientRegistrationConfig> findByTenantId(String tenantId);
}
