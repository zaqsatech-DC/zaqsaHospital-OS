package com.zaqsa.hospital.ipd.repository;

import com.zaqsa.hospital.ipd.entity.Bed;
import com.zaqsa.hospital.ipd.entity.BedStatus;
import com.zaqsa.hospital.ipd.entity.BedType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BedRepository extends JpaRepository<Bed, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bed b JOIN FETCH b.ward WHERE b.id = :bedId AND b.tenantId = :tenantId")
    Optional<Bed> lockBed(@Param("bedId") UUID bedId, @Param("tenantId") String tenantId);

    Optional<Bed> findByIdAndTenantId(UUID id, String tenantId);

    @Query("""
            SELECT b FROM Bed b
            JOIN FETCH b.ward w
            WHERE b.tenantId = :tenantId
              AND b.status = 'AVAILABLE'
              AND b.isActive = true
              AND w.isActive = true
              AND (:wardId IS NULL OR w.id = :wardId)
              AND (:bedType IS NULL OR b.bedType = :bedType)
            ORDER BY w.name ASC, b.bedNumber ASC
            """)
    List<Bed> findAvailableBeds(
            @Param("tenantId") String tenantId,
            @Param("wardId") UUID wardId,
            @Param("bedType") BedType bedType
    );

    List<Bed> findByTenantIdAndWardIdAndIsActiveTrueOrderByBedNumberAsc(String tenantId, UUID wardId);

    List<Bed> findByTenantIdAndIsActiveTrue(String tenantId);

    long countByTenantIdAndWardIdAndStatusAndIsActiveTrue(String tenantId, UUID wardId, BedStatus status);
}
