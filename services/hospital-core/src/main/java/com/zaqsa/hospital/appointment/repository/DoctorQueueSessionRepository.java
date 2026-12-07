package com.zaqsa.hospital.appointment.repository;

import com.zaqsa.hospital.appointment.entity.DoctorQueueSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorQueueSessionRepository extends JpaRepository<DoctorQueueSession, Long> {

    Optional<DoctorQueueSession> findByIdAndTenantId(Long id, String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM DoctorQueueSession s WHERE s.id = :id AND s.tenantId = :tenantId")
    Optional<DoctorQueueSession> lockByIdAndTenantId(@Param("id") Long id, @Param("tenantId") String tenantId);

    List<DoctorQueueSession> findByTenantIdAndDoctorIdAndQueueDateOrderByStartTimeAsc(
            String tenantId, Long doctorId, LocalDate queueDate);

    Optional<DoctorQueueSession> findByTenantIdAndDoctorIdAndQueueDateAndTimingId(
            String tenantId, Long doctorId, LocalDate queueDate, Long timingId);

    List<DoctorQueueSession> findByTenantIdAndQueueDateOrderByDoctorIdAscStartTimeAsc(
            String tenantId, LocalDate queueDate);

    @Modifying
    @Query("DELETE FROM DoctorQueueSession s WHERE s.tenantId = :tenantId AND s.queueDate = :queueDate")
    void deleteByTenantIdAndQueueDate(@Param("tenantId") String tenantId, @Param("queueDate") LocalDate queueDate);
}
