package com.zaqsa.hospital.lab.repository;

import com.zaqsa.hospital.lab.entity.LabResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LabResultRepository extends JpaRepository<LabResult, Long> {

    Optional<LabResult> findByIdAndTenantId(Long id, Long tenantId);

    List<LabResult> findByOrderIdAndTenantIdAndIsLatestTrueOrderByIdAsc(Long orderId, Long tenantId);

    List<LabResult> findByOrderIdAndTenantIdOrderByVersionDescIdAsc(Long orderId, Long tenantId);

    @Query("""
            SELECT r FROM LabResult r
            JOIN FETCH r.order o
            JOIN FETCH o.test t
            WHERE r.tenantId = :tenantId
              AND r.isLatest = true
              AND r.isCritical = true
              AND r.criticalAcknowledgedAt IS NULL
            ORDER BY r.enteredAt ASC
            """)
    List<LabResult> findPendingCriticalResults(@Param("tenantId") Long tenantId);

    boolean existsByOrderIdAndTenantIdAndIsLatestTrueAndIsCriticalTrueAndCriticalAcknowledgedAtIsNull(
            Long orderId, Long tenantId
    );
}
