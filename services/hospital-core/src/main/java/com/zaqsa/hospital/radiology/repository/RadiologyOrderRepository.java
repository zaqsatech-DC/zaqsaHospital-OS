package com.zaqsa.hospital.radiology.repository;

import com.zaqsa.hospital.radiology.entity.RadiologyOrder;
import com.zaqsa.hospital.radiology.entity.RadiologyOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RadiologyOrderRepository extends JpaRepository<RadiologyOrder, Long> {

    Optional<RadiologyOrder> findByUuid(String uuid);

    Optional<RadiologyOrder> findByAccessionNumber(String accessionNumber);

    @Query("SELECT o FROM RadiologyOrder o WHERE o.id = :id AND (o.tenantId = :tenantId OR (:tenantId = 1L AND o.tenantId IS NULL))")
    Optional<RadiologyOrder> findByIdForTenant(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Query("SELECT o FROM RadiologyOrder o WHERE o.encounterId = :encounterId AND (o.tenantId = :tenantId OR (:tenantId = 1L AND o.tenantId IS NULL)) ORDER BY o.orderedAt DESC")
    List<RadiologyOrder> findByEncounterIdForTenant(@Param("encounterId") Long encounterId, @Param("tenantId") Long tenantId);

    @Query("SELECT o FROM RadiologyOrder o WHERE o.patientId = :patientId AND (o.tenantId = :tenantId OR (:tenantId = 1L AND o.tenantId IS NULL)) ORDER BY o.orderedAt DESC")
    List<RadiologyOrder> findByPatientIdForTenant(@Param("patientId") Long patientId, @Param("tenantId") Long tenantId);

    @Query("SELECT o FROM RadiologyOrder o WHERE o.status = :status AND (o.tenantId = :tenantId OR (:tenantId = 1L AND o.tenantId IS NULL)) ORDER BY o.orderedAt ASC")
    List<RadiologyOrder> findByStatusForTenant(@Param("status") RadiologyOrderStatus status, @Param("tenantId") Long tenantId);

    long countByAccessionNumberStartingWith(String prefix);
}
