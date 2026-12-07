package com.zaqsa.hospital.lab.repository;

import com.zaqsa.hospital.lab.entity.LabOrder;
import com.zaqsa.hospital.lab.entity.LabOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface LabOrderRepository extends JpaRepository<LabOrder, Long> {

    Optional<LabOrder> findByIdAndTenantId(Long id, Long tenantId);

    Optional<LabOrder> findByBarcodeAndTenantId(String barcode, Long tenantId);

    List<LabOrder> findByPatientIdAndTenantIdOrderByOrderedAtDesc(Long patientId, Long tenantId);

    List<LabOrder> findByEncounterIdAndTenantIdOrderByOrderedAtDesc(Long encounterId, Long tenantId);

    @Query("""
            SELECT o FROM LabOrder o
            JOIN FETCH o.test t
            WHERE o.tenantId = :tenantId
              AND (:department IS NULL OR LOWER(t.category) = LOWER(:department))
              AND o.status IN :statuses
            ORDER BY
              CASE o.priority
                WHEN com.zaqsa.hospital.lab.entity.LabPriority.STAT THEN 0
                WHEN com.zaqsa.hospital.lab.entity.LabPriority.URGENT THEN 1
                ELSE 2
              END ASC,
              o.orderedAt ASC
            """)
    List<LabOrder> findWorklistByDepartment(
            @Param("tenantId") Long tenantId,
            @Param("department") String department,
            @Param("statuses") List<LabOrderStatus> statuses
    );

    @Query("""
            SELECT DISTINCT o FROM LabOrder o
            JOIN FETCH o.test t
            JOIN LabResult r ON r.order = o
            WHERE o.tenantId = :tenantId
              AND r.isLatest = true
              AND r.isCritical = true
              AND r.criticalAcknowledgedAt IS NULL
            ORDER BY o.orderedAt ASC
            """)
    List<LabOrder> findPendingCritical(@Param("tenantId") Long tenantId);

    @Query("""
            SELECT COUNT(o) FROM LabOrder o
            WHERE o.tenantId = :tenantId
              AND o.collectionTime >= :startOfDay
              AND o.collectionTime < :endOfDay
              AND o.barcode IS NOT NULL
            """)
    long countCollectedToday(
            @Param("tenantId") Long tenantId,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay
    );
}
