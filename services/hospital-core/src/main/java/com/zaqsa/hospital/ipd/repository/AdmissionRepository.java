package com.zaqsa.hospital.ipd.repository;

import com.zaqsa.hospital.ipd.entity.Admission;
import com.zaqsa.hospital.ipd.entity.AdmissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AdmissionRepository extends JpaRepository<Admission, UUID> {

    Optional<Admission> findByIdAndTenantId(UUID id, String tenantId);

    Optional<Admission> findByTenantIdAndAdmissionNumber(String tenantId, String admissionNumber);

    List<Admission> findByTenantIdAndStatusOrderByAdmittedAtDesc(String tenantId, AdmissionStatus status);

    List<Admission> findByTenantIdAndPatientIdOrderByAdmittedAtDesc(String tenantId, UUID patientId);

    @Query("""
            SELECT a FROM Admission a
            WHERE a.tenantId = :tenantId
              AND a.patientId = :patientId
              AND a.status IN ('ADMITTED', 'TRANSFERRED')
            """)
    Optional<Admission> findActiveAdmissionByPatient(@Param("tenantId") String tenantId,
                                                     @Param("patientId") UUID patientId);
}
