package com.zaqsa.hospital.appointment.repository;

import com.zaqsa.hospital.appointment.entity.QueueToken;
import com.zaqsa.hospital.appointment.entity.QueueTokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface QueueTokenRepository extends JpaRepository<QueueToken, Long> {

    Optional<QueueToken> findByIdAndTenantId(Long id, String tenantId);

    List<QueueToken> findByTenantIdAndSessionIdOrderByTokenNumberAsc(String tenantId, Long sessionId);

    List<QueueToken> findByTenantIdAndDoctorIdAndQueueDateOrderBySessionIdAscTokenNumberAsc(
            String tenantId, Long doctorId, LocalDate queueDate);

    List<QueueToken> findByTenantIdAndQueueDate(String tenantId, LocalDate queueDate);

    List<QueueToken> findByTenantIdAndPatientUhidAndQueueDateAndStatusIn(
            String tenantId, String patientUhid, LocalDate queueDate, Collection<QueueTokenStatus> statuses);

    List<QueueToken> findByTenantIdAndPatientUhidAndQueueDateOrderByIssuedAtDesc(
            String tenantId, String patientUhid, LocalDate queueDate);

    Optional<QueueToken> findFirstByTenantIdAndDoctorIdAndQueueDateAndSessionIdAndPatientUhidAndStatusIn(
            String tenantId,
            Long doctorId,
            LocalDate queueDate,
            Long sessionId,
            String patientUhid,
            Collection<QueueTokenStatus> statuses);

    long countByTenantIdAndSessionIdAndStatusIn(
            String tenantId, Long sessionId, Collection<QueueTokenStatus> statuses);

    boolean existsByTenantIdAndSessionId(String tenantId, Long sessionId);

    @Modifying
    @Query("DELETE FROM QueueToken t WHERE t.tenantId = :tenantId AND t.queueDate = :queueDate")
    void deleteByTenantIdAndQueueDate(@Param("tenantId") String tenantId, @Param("queueDate") LocalDate queueDate);

    @Modifying
    @Query("UPDATE QueueToken t SET t.issuedAt = :issuedAt WHERE t.id = :id")
    void updateIssuedAt(@Param("id") Long id, @Param("issuedAt") LocalDateTime issuedAt);

    @Query("""
            SELECT COALESCE(MAX(t.tokenNumber), 0) FROM QueueToken t
            WHERE t.tenantId = :tenantId
              AND t.doctorId = :doctorId
              AND t.queueDate = :queueDate
              AND t.sessionId = :sessionId
            """)
    Integer findMaxTokenNumberForSession(
            @Param("tenantId") String tenantId,
            @Param("doctorId") Long doctorId,
            @Param("queueDate") LocalDate queueDate,
            @Param("sessionId") Long sessionId);
}
