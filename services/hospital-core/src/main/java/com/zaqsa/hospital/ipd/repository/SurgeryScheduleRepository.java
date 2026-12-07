package com.zaqsa.hospital.ipd.repository;

import com.zaqsa.hospital.ipd.entity.SurgerySchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SurgeryScheduleRepository extends JpaRepository<SurgerySchedule, UUID> {

    Optional<SurgerySchedule> findByIdAndTenantId(UUID id, String tenantId);

    List<SurgerySchedule> findByTenantIdAndTheatreIdOrderByScheduledStartAsc(String tenantId, UUID theatreId);

    List<SurgerySchedule> findByTenantIdAndAdmissionIdOrderByScheduledStartAsc(String tenantId, UUID admissionId);

    @Query("""
            SELECT s FROM SurgerySchedule s
            WHERE s.tenantId = :tenantId
              AND s.theatre.id = :theatreId
              AND s.status NOT IN ('CANCELLED', 'COMPLETED', 'POSTPONED')
              AND (:excludeId IS NULL OR s.id <> :excludeId)
              AND s.scheduledStart < :scheduledEnd
              AND s.scheduledEnd > :scheduledStart
            """)
    List<SurgerySchedule> checkTheatreConflict(
            @Param("tenantId") String tenantId,
            @Param("theatreId") UUID theatreId,
            @Param("scheduledStart") Instant scheduledStart,
            @Param("scheduledEnd") Instant scheduledEnd,
            @Param("excludeId") UUID excludeId
    );
}
