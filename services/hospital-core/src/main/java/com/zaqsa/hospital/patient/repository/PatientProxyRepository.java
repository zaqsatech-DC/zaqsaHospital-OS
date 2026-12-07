package com.zaqsa.hospital.patient.repository;

import com.zaqsa.hospital.patient.entity.PatientProxy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PatientProxyRepository extends JpaRepository<PatientProxy, UUID> {

    List<PatientProxy> findByPatientIdAndTenantIdAndActiveTrue(UUID patientId, String tenantId);
}
